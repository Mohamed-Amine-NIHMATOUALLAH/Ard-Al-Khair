"""Verify an extracted engine archive without importing the original workspace."""
from __future__ import annotations

import argparse
from datetime import date, datetime, time, timedelta, timezone
import hashlib
import importlib
import json
import os
from pathlib import Path
import subprocess
import sys
import time as time_module
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


EXPECTED_PATHS = {
    "/irrigation/health",
    "/irrigation/model-info",
    "/irrigation/data-status",
    "/irrigation/forecast",
    "/irrigation/water-needs",
    "/irrigation/recommendation",
    "/irrigation/scenarios",
    "/irrigation/schedule",
    "/irrigation/recalculate",
}
PROTOCOL_SHA256 = "dc3a69d6f427a637653a64bc4f49228bfd33eaa6a3997a713bce4a3a795c6533"
UTC = timezone.utc
CALCULATION_AT = "2026-07-01T12:00:00Z"


def _request(base: str, path: str, body: dict | None = None) -> tuple[int, dict | str | None]:
    data = None if body is None else json.dumps(body).encode("utf-8")
    request = Request(
        base + path,
        data=data,
        headers={"Content-Type": "application/json"} if data is not None else {},
    )
    try:
        with urlopen(request, timeout=240) as response:
            raw = response.read()
            return response.status, json.loads(raw) if raw else None
    except HTTPError as exc:
        return exc.code, exc.read().decode("utf-8", errors="replace")


def _history() -> list[dict]:
    end = date(2026, 6, 30)
    first = end - timedelta(days=511)
    rows = []
    for index in range(512):
        observed = datetime.combine(first + timedelta(days=index), time.min, UTC)
        rows.append({
            "observation_date": observed.isoformat().replace("+00:00", "Z"),
            "available_at": (observed + timedelta(hours=1)).isoformat().replace("+00:00", "Z"),
            "soil_moisture_rootzone_m3_m3": 0.18 + (index % 13) * 0.001,
            "unit": "m3/m3",
            "source": "synthetic-final-release-fixture",
            "quality": "qualified",
            "spatial_resolution_m": 9000,
            "latitude": 31.0,
            "longitude": -7.0,
            "measurement_scope": "regional",
            "provenance": "Synthetic deployment verification; not SMAP or field data.",
        })
    return rows


def _body(mode: str = "simulation") -> dict:
    weather = [{
        "kind": "forecast",
        "issue_at": "2026-07-01T10:00:00Z",
        "valid_at": f"2026-07-0{day}T12:00:00Z",
        "received_at": CALCULATION_AT,
        "source": "synthetic-final-release-fixture",
        "temperature_c": 25.0,
        "relative_humidity_pct": 45.0,
        "wind_speed_m_s": 2.0,
        "solar_radiation_mj_m2": 18.0,
        "precipitation_mm": 0.0,
        "reference_evapotranspiration_mm": 6.0,
        "quality": "synthetic",
        "provenance": "Synthetic deployment verification fixture.",
    } for day in range(1, 4)]
    return {
        "calculation_request": {
            "schema_version": "a07.v1",
            "context": {
                "request_id": "final-extracted-package",
                "farm_id": "synthetic-farm",
                "parcel_id": "synthetic-parcel",
                "crop_id": "synthetic-crop",
                "latitude": 31.0,
                "longitude": -7.0,
                "timezone": "UTC",
                "calculation_at": CALCULATION_AT,
                "analysis_period_start": "2026-07-01",
                "analysis_period_end": "2026-07-03",
                "mode": mode,
            },
            "agronomy": {
                "crop_type": "tomato",
                "growth_stage": "midseason",
                "soil_type": "synthetic",
                "field_capacity_m3_m3": 0.30,
                "permanent_wilting_point_m3_m3": 0.15,
                "root_depth_m": 0.60,
                "depletion_fraction": 0.50,
                "crop_coefficient": 1.05,
                "area_ha": 0.12,
                "irrigation_method": "drip",
                "irrigation_efficiency": 0.85,
                "flow_rate_m3_h": 18.0,
                "irrigation_constraints": {},
            },
            "soil_moisture": _history(),
            "weather": weather,
            "irrigation_history": [],
        },
        "field_rootzone_measurement": {
            "observation_date": "2026-06-30T12:00:00Z",
            "available_at": "2026-06-30T13:00:00Z",
            "soil_moisture_rootzone_m3_m3": 0.232,
            "unit": "m3/m3",
            "source": "synthetic-local-verification-fixture",
            "measurement_scope": "parcel",
            "parcel_id": "synthetic-parcel",
            "quality": "qualified",
            "provenance": "Synthetic deployment verification only.",
        },
        "effective_rain_mm_by_date": {
            "2026-07-01": 0.0,
            "2026-07-02": 0.0,
            "2026-07-03": 0.0,
        },
        "metadata": {"synthetic": True, "not_for_operational_use": True},
    }


def _verify_checksums(release: Path) -> int:
    checksum_file = release / "SHA256SUMS.txt"
    records = {}
    for line in checksum_file.read_text(encoding="utf-8").splitlines():
        expected, relative = line.split("  ", 1)
        records[relative] = expected
    for relative, expected in records.items():
        digest = hashlib.sha256((release / Path(relative)).read_bytes()).hexdigest()
        if digest != expected:
            raise ValueError(f"SHA-256 mismatch: {relative}")
    return len(records)


def verify(release: Path, model_dir: Path, port: int, working_directory: Path,
           server_log: Path, protocol_path: Path | None = None) -> dict:
    release = release.resolve()
    model_dir = model_dir.resolve()
    if protocol_path is None and os.environ.get("ARD_TIMESFM_PROTOCOL_PATH"):
        protocol_path = Path(os.environ["ARD_TIMESFM_PROTOCOL_PATH"])
    if protocol_path is None:
        protocol_path = (
            release / "v4_research" / "experiments"
            / "accelerated_timesfm_a06_frozen" / "protocol.json"
        )
    protocol_path = protocol_path.expanduser().resolve()
    if not protocol_path.is_file():
        raise FileNotFoundError(f"External frozen protocol is missing: {protocol_path}")
    protocol_digest = hashlib.sha256(protocol_path.read_bytes()).hexdigest()
    if protocol_digest != PROTOCOL_SHA256:
        raise ValueError("Frozen A06 protocol SHA-256 mismatch")
    source = (release / "src").resolve()
    if source not in {Path(value).resolve() for value in os.environ.get("PYTHONPATH", "").split(os.pathsep) if value}:
        raise ValueError("PYTHONPATH must point only to the extracted release source directory")
    if not model_dir.is_dir():
        raise FileNotFoundError(f"External model directory is missing: {model_dir}")
    checksum_count = _verify_checksums(release)
    sys.path.insert(0, str(source))
    module_paths = []
    for path in sorted((source / "ard_irrigation").glob("*.py")):
        if path.stem == "__init__":
            continue
        module = importlib.import_module("ard_irrigation." + path.stem)
        module_path = Path(module.__file__).resolve()
        if not module_path.is_relative_to(release):
            raise ImportError(f"Imported outside extracted release: {module_path}")
        module_paths.append(str(module_path))

    env = os.environ.copy()
    env.update({
        "PYTHONPATH": str(source),
        "ARD_TIMESFM_MODEL_DIR": str(model_dir),
        "ARD_TIMESFM_PROTOCOL_PATH": str(protocol_path),
        "ARD_TIMESFM_WEIGHTS_MANIFEST": str(release / "configs" / "timesfm_weights_manifest.json"),
        "PYTHONDONTWRITEBYTECODE": "1",
    })
    server_log.parent.mkdir(parents=True, exist_ok=True)
    with server_log.open("w", encoding="utf-8") as log:
        process = subprocess.Popen(
            [sys.executable, "-m", "uvicorn", "ard_irrigation.api:app",
             "--host", "127.0.0.1", "--port", str(port)],
            cwd=working_directory.resolve(),
            env=env,
            stdout=log,
            stderr=subprocess.STDOUT,
        )
        base = f"http://127.0.0.1:{port}"
        try:
            for _ in range(120):
                if process.poll() is not None:
                    raise RuntimeError(f"Uvicorn exited; inspect {server_log}")
                try:
                    health_status, health = _request(base, "/irrigation/health")
                    if health_status == 200:
                        break
                except (URLError, TimeoutError):
                    time_module.sleep(0.5)
            else:
                raise TimeoutError(f"API did not start on port {port}")
            if health_status != 200:
                raise AssertionError(f"Health returned {health_status}: {health}")

            endpoints = {}
            for name in ("health", "model-info", "data-status"):
                status, payload = _request(base, "/irrigation/" + name)
                if status != 200 or not isinstance(payload, dict):
                    raise AssertionError(f"GET {name} failed: {status}")
                endpoints["GET " + name] = status
            openapi_status, openapi = _request(base, "/openapi.json")
            if openapi_status != 200 or set(openapi["paths"]) != EXPECTED_PATHS:
                raise AssertionError("OpenAPI path set differs from the nine A07 operations")

            body = _body()
            history = body["calculation_request"]["soil_moisture"]
            values = {row["soil_moisture_rootzone_m3_m3"] for row in history}
            if len(history) != 512 or len(values) <= 1:
                raise AssertionError("Forecast fixture must contain 512 nonconstant values")
            status, forecast = _request(base, "/irrigation/forecast", body)
            if status != 200 or len(forecast.get("soil_moisture_forecast", [])) != 3:
                raise AssertionError(f"Forecast business result invalid: {status}")
            rows = forecast["soil_moisture_forecast"]
            if [row["horizon_hours"] for row in rows] != [24, 48, 72]:
                raise AssertionError("Forecast horizons differ from 24/48/72 hours")
            model_information = forecast["model_information"]
            if (model_information.get("context_days") != 512
                    or model_information.get("protocol_sha256") != PROTOCOL_SHA256):
                raise AssertionError("Forecast model information differs from the frozen contract")
            endpoints["POST forecast"] = status

            cache_status, cached = _request(base, "/irrigation/forecast", body)
            cache_result = cached.get("model_information", {}).get("cache_status")
            if cache_status != 200 or cache_result != "reused":
                raise AssertionError(f"Forecast cache was not reused: {cache_status}, {cache_result}")

            operational = _body(mode="operational")
            operational["calculation_request"]["weather"][0]["received_at"] = "2026-07-01T12:01:00Z"
            status, abstention = _request(base, "/irrigation/recommendation", operational)
            recommendation_status = abstention.get("recommendation", {}).get("status")
            reason_codes = abstention.get("recommendation", {}).get("reason_codes", [])
            if (status != 200 or recommendation_status != "ABSTAINED"
                    or "weather_received_after_calculation" not in reason_codes):
                raise AssertionError("Future operational weather did not cause an explicit abstention")

            operational_history = _body(mode="operational")
            operational_history["calculation_request"]["soil_moisture"][-1][
                "available_at"
            ] = "2026-07-01T12:01:00Z"
            status, future_history_result = _request(
                base, "/irrigation/recommendation", operational_history
            )
            future_history_recommendation = future_history_result.get("recommendation", {})
            if (status != 200 or future_history_recommendation.get("status") != "ABSTAINED"
                    or "regional_history_invalid_observation"
                    not in future_history_recommendation.get("reason_codes", [])):
                raise AssertionError("Future regional data did not cause an explicit abstention")

            water_status, water = _request(base, "/irrigation/water-needs", body)
            if water_status != 200 or len(water.get("water_needs_series", [])) != 3:
                raise AssertionError("FAO-56 water-needs output is incomplete")
            endpoints["POST water-needs"] = water_status

            rec_status, rec_result = _request(base, "/irrigation/recommendation", body)
            if rec_status != 200:
                raise AssertionError(f"Recommendation failed: {rec_status}")
            recommendation = rec_result["recommendation"]
            net = recommendation["net_dose_mm"]
            gross = recommendation["gross_dose_mm"]
            volume = recommendation["total_water_volume_m3"]
            duration = recommendation["duration_minutes"]
            expected_net = 47.1
            expected_gross = expected_net / 0.85
            expected_volume = expected_gross * 1200 / 1000
            expected_duration = expected_volume / 18 * 60
            for actual, expected, label in (
                (net, expected_net, "net dose"),
                (gross, expected_gross, "gross dose"),
                (volume, expected_volume, "water volume"),
                (duration, expected_duration, "duration"),
            ):
                if abs(actual - expected) > 1e-8:
                    raise AssertionError(f"FAO-56 {label} differs: {actual} != {expected}")
            if recommendation["automatic_recommendation_authorized"] is not False:
                raise AssertionError("Automatic recommendation must remain unauthorized")
            endpoints["POST recommendation"] = rec_status

            schedule_body = {
                "mode": "simulation",
                "recommendation": recommendation,
                "available_slots": [{
                    "start_at": "2026-07-01T13:00:00Z",
                    "end_at": "2026-07-02T00:00:00Z",
                    "flow_rate_m3_h": 18.0,
                    "irrigation_method": "drip",
                }],
                "now": CALCULATION_AT,
                "synthetic": True,
            }
            schedule_status, schedule = _request(base, "/irrigation/schedule", schedule_body)
            proposal = schedule.get("planning_proposal", {})
            if schedule_status != 200 or proposal.get("human_confirmation_required") is not True:
                raise AssertionError("Schedule result does not preserve human confirmation")
            endpoints["POST schedule"] = schedule_status

            snapshot = {
                "as_of_date": "2026-07-01", "decision_date": "2026-07-01",
                "moisture_source": "field_rootzone", "rootzone_moisture_m3_m3": 0.12,
                "field_capacity_m3_m3": 0.30, "wilting_point_m3_m3": 0.10,
                "root_depth_m": 0.5, "depletion_fraction": 0.5, "kc": 1.05,
                "crop": "tomato", "growth_stage": "midseason", "irrigation_efficiency": 0.85,
                "area_m2": 1200.0, "flow_liters_per_minute": 300.0,
                "irrigation_method": "drip", "irrigation_history": [],
                "weather": [{"date": "2026-07-01", "et0_mm": 6.0, "effective_rain_mm": 0.0}],
            }
            recalc_body = {
                "previous_snapshot": snapshot,
                "current_snapshot": {**snapshot, "weather": [
                    {"date": "2026-07-01", "et0_mm": 7.0, "effective_rain_mm": 0.0}
                ]},
                "previous_recommendation": recommendation,
                "current_moisture_history": history,
                "calculation_at": CALCULATION_AT,
                "significance_thresholds": {
                    "date_change_days": 1.0, "volume_change_m3": 1.0, "dose_change_mm": 1.0
                },
                "mode": "simulation",
                "synthetic": True,
            }
            recalc_status, recalculation = _request(base, "/irrigation/recalculate", recalc_body)
            if recalc_status != 200 or not isinstance(recalculation.get("recalculation"), dict):
                raise AssertionError("Recalculation business result is missing")
            endpoints["POST recalculate"] = recalc_status

            scenarios_body = {
                "calculation": body,
                "alternatives": {
                    "no_additional_irrigation": {},
                    "proposed_irrigation": {"date": "2026-07-01", "net_dose_mm": 10.0},
                    "postponed_irrigation": {"date": "2026-07-02", "net_dose_mm": 10.0},
                },
            }
            scenarios_status, scenarios = _request(base, "/irrigation/scenarios", scenarios_body)
            scenario_count = len(scenarios.get("scenario_comparison", {}).get("scenarios", {}))
            if scenarios_status != 200 or scenario_count != 3:
                raise AssertionError("Scenario comparison did not return all three alternatives")
            endpoints["POST scenarios"] = scenarios_status

            model_status, model_info = _request(base, "/irrigation/model-info")
            if (model_status != 200 or model_info.get("weights_loaded") is not True
                    or model_info.get("parameter_count") != 231289280
                    or model_info.get("context_days") != 512
                    or model_info.get("protocol_sha256") != PROTOCOL_SHA256):
                raise AssertionError("Real TimesFM weights were not loaded")
            return {
                "status": "PASS",
                "release_root": str(release),
                "process_working_directory": str(working_directory.resolve()),
                "python": sys.version.split()[0],
                "checksum_entries_verified": checksum_count,
                "imported_package_modules": len(module_paths),
                "imports_within_extracted_release": True,
                "port": port,
                "openapi_operations": len(openapi["paths"]),
                "endpoint_results": endpoints,
                "timesfm_inference": {
                    "weights_loaded": True,
                    "context_days": forecast["model_information"]["context_days"],
                    "horizons_hours": [row["horizon_hours"] for row in rows],
                    "history_count": len(history),
                    "nonconstant_history_values": len(values),
                    "protocol_sha256": forecast["model_information"]["protocol_sha256"],
                    "synthetic_fixture": True,
                },
                "forecast_cache_status": cache_result,
                "future_operational_weather": {
                    "recommendation_status": recommendation_status,
                    "abstention_reason": "weather_received_after_calculation",
                },
                "future_operational_regional_observation": {
                    "recommendation_status": future_history_recommendation.get("status"),
                    "abstention_reason": "regional_history_invalid_observation",
                },
                "fao56_reference": {
                    "net_dose_mm": net,
                    "gross_dose_mm": gross,
                    "water_volume_m3": volume,
                    "duration_minutes": duration,
                    "automatic_recommendation_authorized": False,
                },
                "scenario_count": scenario_count,
                "operationally_validated": health["operationally_validated"],
                "operational_inputs_ready": health["operational_inputs_ready"],
            }
        finally:
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=20)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait(timeout=20)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--release-root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--model-dir", type=Path, default=os.environ.get("ARD_TIMESFM_MODEL_DIR"))
    parser.add_argument("--protocol-path", type=Path,
                        default=os.environ.get("ARD_TIMESFM_PROTOCOL_PATH"))
    parser.add_argument("--port", type=int, default=8001)
    parser.add_argument("--working-directory", type=Path, default=Path.home())
    parser.add_argument("--server-log", type=Path, default=Path("a081-server.log"))
    parser.add_argument("--result-json", type=Path, default=Path("a081-verification.json"))
    args = parser.parse_args()
    if args.model_dir is None:
        parser.error("--model-dir or ARD_TIMESFM_MODEL_DIR is required")
    result = verify(
        args.release_root,
        args.model_dir,
        args.port,
        args.working_directory,
        args.server_log,
        args.protocol_path,
    )
    args.result_json.parent.mkdir(parents=True, exist_ok=True)
    args.result_json.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()

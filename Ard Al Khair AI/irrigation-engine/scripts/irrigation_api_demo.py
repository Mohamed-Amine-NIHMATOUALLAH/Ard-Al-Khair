"""Run every irrigation API operation against reproducible synthetic inputs."""
from __future__ import annotations

import argparse
from copy import deepcopy
from datetime import date, datetime, time, timedelta, timezone
import json
from pathlib import Path
import sys

from fastapi.testclient import TestClient

PROJECT_ROOT = Path(__file__).resolve().parents[1]
if str(PROJECT_ROOT / "src") not in sys.path:
    sys.path.insert(0, str(PROJECT_ROOT / "src"))
if __package__:
    from scripts.demo import scenario as development_scenario
else:
    from demo import scenario as development_scenario

from ard_irrigation.api import CalculationInput, _snapshot, app
from ard_irrigation.timesfm_adapter import CONTEXT_DAYS


FIXTURE_PATH = PROJECT_ROOT / "examples" / "a080_qualified_data.example.json"
DEVELOPMENT_PANEL_PATH = PROJECT_ROOT / "data" / "processed" / "daily_panel.csv.gz"
DEVELOPMENT_MANIFEST_PATH = (
    PROJECT_ROOT
    / "v4_research"
    / "datasets"
    / "historical_r03e_20261205T153321570928Z"
    / "manifest.json"
)
HISTORICAL_GRID_ID = "2747"
CALCULATION_AT = "2026-07-01T12:00:00Z"


def build_demo_request() -> dict:
    fixture = json.loads(FIXTURE_PATH.read_text(encoding="utf-8-sig"))
    request = deepcopy(fixture["calculation_request"])
    context = request["context"]
    context.update(
        request_id="synthetic-api-demo",
        farm_id="synthetic-farm",
        parcel_id="synthetic-parcel",
        crop_id="synthetic-crop",
        latitude=31.0,
        longitude=-7.0,
        calculation_at=CALCULATION_AT,
        analysis_period_start="2026-07-01",
        analysis_period_end="2026-07-03",
        mode="simulation",
    )
    source_snapshot = development_scenario()
    request["agronomy"] = {
        "crop_type": source_snapshot["crop"],
        "growth_stage": source_snapshot["growth_stage"],
        "soil_type": "synthetic-development-fixture",
        "field_capacity_m3_m3": source_snapshot["field_capacity_m3_m3"],
        "permanent_wilting_point_m3_m3": source_snapshot["wilting_point_m3_m3"],
        "root_depth_m": source_snapshot["root_depth_m"],
        "depletion_fraction": source_snapshot["depletion_fraction"],
        "crop_coefficient": source_snapshot["kc"],
        "area_ha": source_snapshot["area_m2"] / 10_000,
        "irrigation_method": "drip",
        "irrigation_efficiency": source_snapshot["irrigation_efficiency"],
        "flow_rate_m3_h": source_snapshot["flow_liters_per_minute"] * 60 / 1000,
        "irrigation_constraints": {},
    }
    request["irrigation_history"] = []
    effective_rain = {}
    request["weather"] = []
    for index, row in enumerate(source_snapshot["weather"]):
        day = date(2026, 7, 1) + timedelta(days=index)
        day_text = day.isoformat()
        effective_rain[day_text] = row["effective_rain_mm"]
        request["weather"].append({
            "kind": "forecast",
            "issue_at": None,
            "valid_at": f"{day_text}T12:00:00Z",
            "received_at": CALCULATION_AT,
            "source": "synthetic-development-fixture",
            "temperature_c": 25.0,
            "relative_humidity_pct": 45.0,
            "wind_speed_m_s": 2.0,
            "solar_radiation_mj_m2": 18.0,
            "precipitation_mm": row["effective_rain_mm"],
            "reference_evapotranspiration_mm": row["et0_mm"],
            "quality": "synthetic",
            "provenance": "Synthetic development example; not a weather observation.",
        })
    return {
        "calculation_request": request,
        "field_rootzone_measurement": {
            "observation_date": "2026-06-30T12:00:00Z",
            "available_at": "2026-06-30T13:00:00Z",
            "soil_moisture_rootzone_m3_m3": source_snapshot["rootzone_moisture_m3_m3"],
            "unit": "m3/m3",
            "source": "synthetic-development-fixture",
            "measurement_scope": "parcel",
            "parcel_id": context["parcel_id"],
            "quality": "qualified",
            "provenance": "Synthetic development example; not a field observation.",
        },
        "effective_rain_mm_by_date": effective_rain,
        "metadata": {
            "synthetic": True,
            "not_for_operational_use": True,
            "source_fixture": "examples/a080_qualified_data.example.json + scripts/demo.py",
        },
    }


def build_historical_timesfm_request() -> tuple[dict, dict]:
    import pandas as pd

    manifest = json.loads(DEVELOPMENT_MANIFEST_PATH.read_text(encoding="utf-8-sig"))
    materialized_at = datetime.fromisoformat(manifest["created_at_utc"]).astimezone(timezone.utc)
    materialized_at_text = materialized_at.isoformat(timespec="seconds").replace("+00:00", "Z")
    panel = pd.read_csv(
        DEVELOPMENT_PANEL_PATH,
        usecols=[
            "date",
            "grid_id",
            "latitude",
            "longitude",
            "couverture_terre_pct",
            "sm_rootzone",
            "sm_surface",
        ],
        dtype={"grid_id": "string"},
    )
    panel = panel.loc[panel["grid_id"] == HISTORICAL_GRID_ID].copy()
    panel["date"] = pd.to_datetime(panel["date"], utc=True, errors="raise").dt.normalize()
    expected_dates = pd.date_range("2020-01-01", periods=CONTEXT_DAYS, freq="D", tz="UTC")
    panel = (
        panel.loc[panel["date"].isin(expected_dates)]
        .sort_values("date")
        .reset_index(drop=True)
    )
    if len(panel) != CONTEXT_DAYS or not panel["date"].equals(pd.Series(expected_dates)):
        raise ValueError("Le panneau de développement ne contient plus l’historique quotidien attendu.")
    rootzone = pd.to_numeric(panel["sm_rootzone"], errors="raise")
    land_cover = pd.to_numeric(panel["couverture_terre_pct"], errors="raise")
    if (
        not rootzone.map(lambda value: pd.notna(value) and 0 <= value <= 1).all()
        or rootzone.nunique() <= 1
        or not land_cover.ge(50).all()
    ):
        raise ValueError("L’historique de développement est incomplet, constant ou hors critères spatiaux.")
    if panel["latitude"].nunique() != 1 or panel["longitude"].nunique() != 1:
        raise ValueError("L’historique de développement doit provenir d’une seule cellule de grille.")

    latitude = float(panel["latitude"].iloc[0])
    longitude = float(panel["longitude"].iloc[0])
    history = []
    for row, theta in zip(panel.to_dict("records"), rootzone, strict=True):
        observed_at = row["date"].strftime("%Y-%m-%dT00:00:00Z")
        surface = row["sm_surface"]
        history.append({
            "observation_date": observed_at,
            "available_at": materialized_at_text,
            "soil_moisture_rootzone_m3_m3": float(theta),
            "soil_moisture_surface_m3_m3": None if pd.isna(surface) else float(surface),
            "unit": "m3/m3",
            "source": "historical-development-panel",
            "quality": "historical_development_unqualified",
            "spatial_resolution_m": None,
            "cell_id": f"development-grid-{HISTORICAL_GRID_ID}",
            "granule_id": None,
            "latitude": latitude,
            "longitude": longitude,
            "measurement_scope": "regional",
            "provenance": (
                "Jeu de développement historique; horodatage d’arrivée fournisseur "
                "indisponible. available_at correspond à la matérialisation locale "
                "du panneau et ne qualifie pas la fraîcheur opérationnelle."
            ),
        })

    fixture = json.loads(FIXTURE_PATH.read_text(encoding="utf-8-sig"))
    request = deepcopy(fixture["calculation_request"])
    context = request["context"]
    context.update(
        request_id="historical-timesfm-development-demo",
        farm_id="historical-development",
        parcel_id=f"development-grid-{HISTORICAL_GRID_ID}",
        crop_id="regional-series-not-applicable",
        latitude=latitude,
        longitude=longitude,
        calculation_at=materialized_at_text,
        analysis_period_start=materialized_at.date().isoformat(),
        analysis_period_end=(materialized_at.date() + timedelta(days=2)).isoformat(),
        mode="historical",
    )
    request.update(
        agronomy={},
        soil_moisture=history,
        weather=[],
        irrigation_history=[],
    )
    provenance = {
        "source_dataset": "data/processed/daily_panel.csv.gz",
        "dataset_manifest": (
            "v4_research/datasets/historical_r03e_20261205T153321570928Z/manifest.json"
        ),
        "dataset_materialized_at_utc": materialized_at_text,
        "grid_id": HISTORICAL_GRID_ID,
        "measurement_scope": "regional",
        "observation_count": len(history),
        "observation_start": history[0]["observation_date"],
        "observation_end": history[-1]["observation_date"],
        "unique_rootzone_values": int(rootzone.nunique()),
        "rootzone_min_m3_m3": float(rootzone.min()),
        "rootzone_max_m3_m3": float(rootzone.max()),
        "available_at_semantics": (
            "Horodatage de matérialisation locale du jeu; l’horodatage de réception "
            "de chaque observation n’est pas fourni et aucune fraîcheur opérationnelle "
            "n’en est déduite."
        ),
        "not_for_operational_use": True,
    }
    return {
        "calculation_request": request,
        "metadata": {
            "synthetic": False,
            "not_for_operational_use": True,
            "historical_development": provenance,
        },
    }, provenance


def run_demo() -> dict:
    body = build_demo_request()
    request = body["calculation_request"]
    with TestClient(app) as client:
        result = {
            "health": client.get("/irrigation/health").json(),
            "model_info": client.get("/irrigation/model-info").json(),
            "data_status": client.get("/irrigation/data-status").json(),
            "forecast": client.post("/irrigation/forecast", json=body).json(),
            "model_info_after_inference": client.get("/irrigation/model-info").json(),
            "water_needs": client.post("/irrigation/water-needs", json=body).json(),
            "recommendation": client.post("/irrigation/recommendation", json=body).json(),
        }
        recommendation = result["recommendation"]["recommendation"]
        snapshot = _snapshot(CalculationInput.model_validate(body), request)
        revised_snapshot = {**snapshot, "kc": snapshot["kc"] * 1.05}
        forecast_info = result["forecast"]["model_information"]
        previous_forecast = {
            **forecast_info,
            "forecast": result["forecast"]["soil_moisture_forecast"],
        }
        schedule_day = recommendation.get("recommended_date") or request["context"]["analysis_period_start"]
        start = datetime.combine(date.fromisoformat(schedule_day), time(13), timezone.utc)
        if start <= datetime.fromisoformat(CALCULATION_AT.replace("Z", "+00:00")):
            start = datetime.combine(date.fromisoformat(schedule_day) + timedelta(days=1), time(8), timezone.utc)
        end = start + timedelta(hours=12)
        result["schedule"] = client.post("/irrigation/schedule", json={
            "mode": "simulation",
            "recommendation": recommendation,
            "available_slots": [{
                "start_at": start.isoformat().replace("+00:00", "Z"),
                "end_at": end.isoformat().replace("+00:00", "Z"),
                "flow_rate_m3_h": request["agronomy"]["flow_rate_m3_h"],
                "irrigation_method": request["agronomy"]["irrigation_method"],
            }],
            "now": CALCULATION_AT,
            "synthetic": True,
        }).json()
        result["recalculation"] = client.post("/irrigation/recalculate", json={
            "previous_snapshot": snapshot,
            "current_snapshot": revised_snapshot,
            "previous_recommendation": recommendation,
            "existing_plan": {
                "plan_id": "synthetic-confirmed-plan",
                "recommended_date": recommendation.get("recommended_date"),
                "water_volume_m3": recommendation.get("total_water_volume_m3"),
                "status": "CONFIRMED",
                "revision": 1,
            },
            "previous_forecast": previous_forecast,
            "current_moisture_history": request["soil_moisture"],
            "calculation_at": CALCULATION_AT,
            "significance_thresholds": {
                "date_change_days": 1.0,
                "volume_change_m3": 1.0,
                "dose_change_mm": 1.0,
            },
            "mode": "simulation",
            "synthetic": True,
        }).json()
        result["scenarios"] = client.post("/irrigation/scenarios", json={
            "calculation": body,
            "alternatives": {
                "no_additional_irrigation": {},
                "proposed_irrigation": {
                    "date": request["context"]["analysis_period_start"],
                    "net_dose_mm": 10.0,
                },
                "postponed_irrigation": {
                    "date": request["context"]["analysis_period_end"],
                    "net_dose_mm": 10.0,
                },
            },
        }).json()
        operational_body = deepcopy(body)
        operational_body["calculation_request"]["context"]["mode"] = "operational"
        result["operational_abstention"] = client.post(
            "/irrigation/recommendation", json=operational_body
        ).json()
    return result


def run_historical_timesfm_demo() -> dict:
    body, provenance = build_historical_timesfm_request()
    with TestClient(app) as client:
        response = client.post("/irrigation/forecast", json=body)
        if response.status_code != 200:
            raise RuntimeError(f"La démonstration historique a échoué : {response.text}")
        forecast = response.json()
        model_info = client.get("/irrigation/model-info").json()
    if len(forecast["soil_moisture_forecast"]) != len((24, 48, 72)):
        raise ArithmeticError("La démonstration TimesFM ne retourne pas les trois horizons attendus.")
    history = forecast.pop("soil_moisture_history")
    return {
        "demo_mode": "historical_development",
        "not_for_operational_use": True,
        "historical_input": {
            **provenance,
            "returned_history_rows": len(history),
            "data_origin": forecast["metadata"]["data_origin"],
        },
        "forecast_response": forecast,
        "model_info_after_inference": model_info,
    }


def write_examples(destination: Path) -> list[Path]:
    destination.mkdir(parents=True, exist_ok=True)
    forecast_body = build_demo_request()
    compact_body = deepcopy(forecast_body)
    compact_body["calculation_request"]["soil_moisture"] = []

    def write(name: str, value: dict) -> Path:
        path = destination / name
        path.write_text(
            json.dumps(value, ensure_ascii=False, allow_nan=False, indent=2) + "\n",
            encoding="utf-8",
        )
        return path

    paths = [write("forecast.request.json", forecast_body)]
    paths.append(write("water-needs.request.json", compact_body))
    paths.append(write("recommendation.request.json", compact_body))
    with TestClient(app) as client:
        recommendation = client.post(
            "/irrigation/recommendation", json=compact_body
        ).json()["recommendation"]
        paths.extend([
            write("health.response.json", client.get("/irrigation/health").json()),
            write("model-info.response.json", client.get("/irrigation/model-info").json()),
            write("data-status.response.json", client.get("/irrigation/data-status").json()),
        ])
        schedule_day = recommendation.get("recommended_date") or "2026-07-01"
        start = datetime.combine(date.fromisoformat(schedule_day), time(13), timezone.utc)
        if start <= datetime.fromisoformat(CALCULATION_AT.replace("Z", "+00:00")):
            start = datetime.combine(date.fromisoformat(schedule_day) + timedelta(days=1), time(8), timezone.utc)
        schedule_input = {
            "mode": "simulation",
            "recommendation": recommendation,
            "available_slots": [{
                "start_at": start.isoformat().replace("+00:00", "Z"),
                "end_at": (start + timedelta(hours=12)).isoformat().replace("+00:00", "Z"),
                "flow_rate_m3_h": compact_body["calculation_request"]["agronomy"]["flow_rate_m3_h"],
                "irrigation_method": compact_body["calculation_request"]["agronomy"]["irrigation_method"],
            }],
            "now": CALCULATION_AT,
            "synthetic": True,
        }
        paths.append(write("schedule.request.json", schedule_input))
        snapshot = _snapshot(
            CalculationInput.model_validate(compact_body),
            compact_body["calculation_request"],
        )
        paths.append(write("recalculate.request.json", {
            "previous_snapshot": snapshot,
            "current_snapshot": {**snapshot, "kc": snapshot["kc"] * 1.05},
            "previous_recommendation": recommendation,
            "existing_plan": {
                "plan_id": "synthetic-confirmed-plan",
                "recommended_date": recommendation.get("recommended_date"),
                "water_volume_m3": recommendation.get("total_water_volume_m3"),
                "status": "CONFIRMED",
                "revision": 1,
            },
            "current_moisture_history": [],
            "calculation_at": CALCULATION_AT,
            "significance_thresholds": {
                "date_change_days": 1.0,
                "volume_change_m3": 1.0,
                "dose_change_mm": 1.0,
            },
            "mode": "simulation",
            "synthetic": True,
        }))
        paths.append(write("scenarios.request.json", {
            "calculation": compact_body,
            "alternatives": {
                "no_additional_irrigation": {},
                "proposed_irrigation": {
                    "date": compact_body["calculation_request"]["context"]["analysis_period_start"],
                    "net_dose_mm": 10.0,
                },
                "postponed_irrigation": {
                    "date": compact_body["calculation_request"]["context"]["analysis_period_end"],
                    "net_dose_mm": 10.0,
                },
            },
        }))
    return paths


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, help="Optional JSON result destination.")
    parser.add_argument(
        "--write-examples",
        action="store_true",
        help="Write request/response JSON examples without running TimesFM.",
    )
    parser.add_argument(
        "--historical-timesfm",
        action="store_true",
        help="Run TimesFM on a non-constant historical development series.",
    )
    parser.add_argument(
        "--examples-dir",
        type=Path,
        default=PROJECT_ROOT / "examples" / "api",
        help="Destination used with --write-examples.",
    )
    args = parser.parse_args()
    if args.write_examples:
        paths = write_examples(args.examples_dir)
        print(json.dumps({"examples_written": [str(path) for path in paths]}, ensure_ascii=False, indent=2))
        return
    result = run_historical_timesfm_demo() if args.historical_timesfm else run_demo()
    encoded = json.dumps(result, ensure_ascii=False, allow_nan=False, indent=2)
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(encoded + "\n", encoding="utf-8")
    print(encoded)


if __name__ == "__main__":
    main()

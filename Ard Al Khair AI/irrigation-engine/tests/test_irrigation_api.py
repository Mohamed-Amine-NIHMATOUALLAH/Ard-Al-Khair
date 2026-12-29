import json
import unittest
from copy import deepcopy
from datetime import date, datetime, timedelta, timezone
from concurrent.futures import ThreadPoolExecutor
from unittest.mock import Mock, patch

from fastapi.testclient import TestClient

from ard_irrigation.api import IrrigationRuntime, app
from ard_irrigation.timesfm_adapter import history_fingerprint


UTC = timezone.utc
CALCULATION_AT = "2026-07-01T12:00:00Z"


def _history():
    first = date(2025, 2, 5)
    return [{
        "observation_date": datetime.combine(
            first + timedelta(days=index), datetime.min.time(), UTC
        ).isoformat().replace("+00:00", "Z"),
        "available_at": datetime.combine(
            first + timedelta(days=index), datetime.min.time(), UTC
        ).replace(hour=1).isoformat().replace("+00:00", "Z"),
        "soil_moisture_rootzone_m3_m3": 0.2 + index % 5 / 1000,
        "unit": "m3/m3",
        "source": "synthetic-development-history",
        "quality": "qualified",
        "spatial_resolution_m": 9000,
        "latitude": 31.0,
        "longitude": -7.0,
        "measurement_scope": "regional",
        "provenance": "Synthetic test fixture; not a NASA observation.",
    } for index in range(512)]


def _body(mode="simulation"):
    weather = []
    for day in range(1, 4):
        weather.append({
            "kind": "forecast",
            "issue_at": None,
            "valid_at": f"2026-07-0{day}T12:00:00Z",
            "received_at": CALCULATION_AT,
            "source": "synthetic-weather-fixture",
            "temperature_c": 25.0,
            "relative_humidity_pct": 45.0,
            "wind_speed_m_s": 2.0,
            "solar_radiation_mj_m2": 18.0,
            "precipitation_mm": 0.0,
            "reference_evapotranspiration_mm": 6.0,
            "quality": "synthetic",
            "provenance": "Synthetic test fixture.",
        })
    return {
        "calculation_request": {
            "schema_version": "a07.v1",
            "context": {
                "request_id": "api-test",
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
                "permanent_wilting_point_m3_m3": 0.10,
                "root_depth_m": 0.5,
                "depletion_fraction": 0.5,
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
            "soil_moisture_rootzone_m3_m3": 0.12,
            "unit": "m3/m3",
            "source": "synthetic-local-sensor",
            "measurement_scope": "parcel",
            "parcel_id": "synthetic-parcel",
            "quality": "qualified",
            "provenance": "Synthetic test fixture; not a field observation.",
        },
        "effective_rain_mm_by_date": {
            "2026-07-01": 0.0,
            "2026-07-02": 0.0,
            "2026-07-03": 0.0,
        },
        "metadata": {"synthetic": True},
    }


class FakeRuntime:
    model_loaded = False

    def __init__(self):
        self.forecast_calls = 0
        self.last_forecast_request = None

    def model_info(self):
        return {
            "model_id": "google/timesfm-2.5-200m-pytorch",
            "model_revision": "frozen-test",
            "parameter_count": 231289280,
            "context_days": 512,
            "horizons_hours": [24, 48, 72],
            "protocol_sha256": "test",
            "weights_available_locally": True,
            "weights_loaded": False,
            "inference_device": "cpu",
            "automatic_irrigation_authorized": False,
            "operationally_validated": False,
        }

    def forecast(self, _history, _calculation_at):
        self.forecast_calls += 1
        self.last_forecast_request = (len(_history), _calculation_at)
        return {
            "model_id": "google/timesfm-2.5-200m-pytorch",
            "model_revision": "frozen-test",
            "protocol_sha256": "test",
            "context_days": 512,
            "input_fingerprint": "synthetic-fingerprint",
            "valid_until": "2026-07-03T00:00:00Z",
            "quantile_levels": {"q10": 0.1, "q50": 0.5, "q90": 0.9},
            "limits": ["Fixture de test; aucune validation opérationnelle."],
            "forecast": [{
                "valid_at": f"2026-07-0{index + 1}T00:00:00Z",
                "horizon_hours": 24 * (index + 1),
                "unit": "m3/m3",
                "q10": 0.18,
                "q50": 0.20,
                "q90": 0.22,
            } for index in range(3)],
            "cache_status": "computed",
        }

    def adapter(self):
        raise AssertionError("This request should not load TimesFM.")


class IrrigationApiTests(unittest.TestCase):
    def setUp(self):
        self.runtime = FakeRuntime()
        self.patch = patch("ard_irrigation.api.runtime", self.runtime)
        self.patch.start()
        self.addCleanup(self.patch.stop)
        self.client = TestClient(app)
        self.addCleanup(self.client.close)
        self.body = _body()

    def test_service_starts_and_exposes_a07_openapi_contract(self):
        root = self.client.get("/", follow_redirects=False)
        health = self.client.get("/irrigation/health")
        model = self.client.get("/irrigation/model-info")
        data_status = self.client.get("/irrigation/data-status")
        openapi = self.client.get("/openapi.json")
        self.assertEqual(root.status_code, 307)
        self.assertEqual(root.headers["location"], "/docs")
        self.assertEqual(health.status_code, 200)
        self.assertTrue(health.json()["integration_ready"])
        self.assertFalse(health.json()["operationally_validated"])
        self.assertEqual(model.json()["parameter_count"], 231289280)
        self.assertEqual(model.json()["context_days"], 512)
        self.assertEqual(data_status.status_code, 200)
        self.assertFalse(data_status.json()["readiness"]["operational_inputs_ready"])
        self.assertEqual(openapi.status_code, 200)
        self.assertIn("A07CalculationRequest", openapi.json()["components"]["schemas"])
        self.assertIn("DashboardResponse", openapi.json()["components"]["schemas"])

    def test_runtime_serializes_concurrent_requests_for_the_same_history(self):
        runtime = IrrigationRuntime()
        adapter = Mock()
        adapter.forecast.return_value = {"valid_until": "2026-07-03T00:00:00Z"}
        runtime._adapter = adapter
        history = _history()

        with ThreadPoolExecutor(max_workers=8) as executor:
            results = list(executor.map(
                lambda _: runtime.forecast(history, CALCULATION_AT),
                range(16),
            ))

        self.assertEqual(adapter.forecast.call_count, 1)
        self.assertEqual(sum(row["cache_status"] == "computed" for row in results), 1)
        self.assertEqual(sum(row["cache_status"] == "reused" for row in results), 15)

    def test_forecast_cache_is_bounded_to_64_histories(self):
        runtime = IrrigationRuntime()
        adapter = Mock()
        adapter.forecast.side_effect = lambda *_args, **_kwargs: {
            "valid_until": "2026-07-03T00:00:00Z",
        }
        runtime._adapter = adapter
        first_fingerprint = history_fingerprint(_history())

        for index in range(65):
            history = _history()
            history[-1]["soil_moisture_rootzone_m3_m3"] += index / 100_000
            runtime.forecast(history, CALCULATION_AT)

        self.assertEqual(len(runtime._forecasts), 64)
        self.assertNotIn(first_fingerprint, runtime._forecasts)

    def test_forecast_runs_through_runtime_and_serializes_a07_quantiles(self):
        response = self.client.post("/irrigation/forecast", json=self.body)
        self.assertEqual(response.status_code, 200, response.text)
        result = response.json()
        self.assertEqual(result["schema_version"], "a07.v1")
        self.assertEqual([row["horizon_hours"] for row in result["soil_moisture_forecast"]], [24, 48, 72])
        self.assertEqual(self.runtime.forecast_calls, 1)
        json.dumps(result, allow_nan=False)

    def test_operational_forecast_runs_timesfm_only_after_regional_qualification(self):
        body = _body("operational")
        with patch(
            "ard_irrigation.api.assemble_a07_calculation_request",
            return_value={"readiness": {
                "regional_forecast_ready": True,
                "operational_recommendation_ready": True,
            }},
        ):
            response = self.client.post("/irrigation/forecast", json=body)
        self.assertEqual(response.status_code, 200, response.text)
        result = response.json()
        self.assertEqual(len(result["soil_moisture_forecast"]), 3)
        self.assertTrue(result["data_quality"]["regional_forecast_ready"])
        self.assertTrue(result["data_quality"]["operational_inputs_ready"])
        self.assertEqual(self.runtime.forecast_calls, 1)

    def test_operational_forecast_abstains_without_a_qualified_regional_contract(self):
        response = self.client.post("/irrigation/forecast", json=_body("operational"))
        self.assertEqual(response.status_code, 200, response.text)
        result = response.json()["soil_moisture_forecast"]
        self.assertEqual(result["status"], "ABSTAINED")
        self.assertIn("regional_history_contract_unverified", result["reason_codes"])
        self.assertNotIn("field_rootzone_measurement_required", result["reason_codes"])
        self.assertNotIn("weather_source_unavailable", result["reason_codes"])
        self.assertEqual(self.runtime.forecast_calls, 0)

    def test_water_needs_and_recommendation_use_existing_fao56_engine(self):
        water = self.client.post("/irrigation/water-needs", json=self.body)
        recommendation = self.client.post("/irrigation/recommendation", json=self.body)
        self.assertEqual(water.status_code, 200, water.text)
        self.assertEqual(recommendation.status_code, 200, recommendation.text)
        water_result = water.json()
        self.assertAlmostEqual(water_result["irrigation_threshold"]["taw_mm"], 100.0)
        self.assertAlmostEqual(water_result["irrigation_threshold"]["raw_mm"], 50.0)
        self.assertAlmostEqual(
            water_result["irrigation_threshold"]["volumetric_threshold_m3_m3"], 0.20
        )
        self.assertAlmostEqual(water_result["evapotranspiration_series"][0]["etc_mm"], 6.3)
        self.assertEqual(len(water_result["soil_moisture_history"]), 512)
        self.assertEqual(water_result["soil_moisture_history"][0]["measurement_scope"], "regional")
        proposal = recommendation.json()["recommendation"]
        self.assertEqual(proposal["decision"], "IRRIGATE_NOW")
        self.assertFalse(proposal["automatic_recommendation_authorized"])
        self.assertTrue(proposal["human_confirmation_required"])
        self.assertTrue(recommendation.json()["metadata"]["synthetic_or_historical"])
        json.dumps(recommendation.json(), allow_nan=False)

        regional_only = deepcopy(self.body)
        regional_only.pop("field_rootzone_measurement")
        regional_response = self.client.post("/irrigation/water-needs", json=regional_only)
        self.assertEqual(regional_response.status_code, 200, regional_response.text)
        regional_result = regional_response.json()
        self.assertIsNone(regional_result["current_conditions"]["rootzone_moisture_m3_m3"])
        self.assertEqual(
            regional_result["soil_moisture_history"][0]["measurement_scope"], "regional"
        )
        self.assertAlmostEqual(
            regional_result["irrigation_threshold"]["volumetric_threshold_m3_m3"], 0.20
        )

    def test_schedule_proposal_requires_a_slot_and_human_confirmation(self):
        recommendation = self.client.post("/irrigation/recommendation", json=self.body).json()["recommendation"]
        response = self.client.post("/irrigation/schedule", json={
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
        })
        self.assertEqual(response.status_code, 200, response.text)
        proposal = response.json()["planning_proposal"]
        self.assertTrue(proposal["constraints_satisfied"])
        self.assertTrue(proposal["human_confirmation_required"])
        self.assertFalse(response.json()["metadata"]["automatic_actuation_authorized"])

    def test_demonstration_is_explicitly_synthetic(self):
        response = self.client.get("/irrigation/demo/schedule")
        self.assertEqual(response.status_code, 200, response.text)
        data = response.json()
        self.assertTrue(data["metadata"]["demonstration"])
        self.assertEqual(data["metadata"]["mode"], "simulation")
        self.assertFalse(data["metadata"]["operationally_validated"])
        self.assertTrue(data["planning_proposal"]["human_confirmation_required"])

    def test_recalculation_preserves_confirmed_plan_and_scenarios_compare(self):
        recommendation = self.client.post("/irrigation/recommendation", json=self.body).json()["recommendation"]
        calls_before_recalculation = self.runtime.forecast_calls
        snapshot = {
            "as_of_date": "2026-07-01",
            "decision_date": "2026-07-01",
            "moisture_source": "field_rootzone",
            "rootzone_moisture_m3_m3": 0.12,
            "field_capacity_m3_m3": 0.30,
            "wilting_point_m3_m3": 0.10,
            "root_depth_m": 0.5,
            "depletion_fraction": 0.5,
            "kc": 1.05,
            "crop": "tomato",
            "growth_stage": "midseason",
            "irrigation_efficiency": 0.85,
            "area_m2": 1200.0,
            "flow_liters_per_minute": 300.0,
            "irrigation_method": "drip",
            "irrigation_history": [],
            "weather": [
                {"date": "2026-07-01", "et0_mm": 6.0, "effective_rain_mm": 0.0},
            ],
        }
        current_snapshot = {
            **snapshot,
            "weather": [{"date": "2026-07-01", "et0_mm": 7.0, "effective_rain_mm": 0.0}],
        }
        moisture_history = self.body["calculation_request"]["soil_moisture"]
        recalculated = self.client.post("/irrigation/recalculate", json={
            "previous_snapshot": snapshot,
            "current_snapshot": current_snapshot,
            "previous_recommendation": recommendation,
            "existing_plan": {
                "plan_id": "confirmed-plan",
                "recommended_date": recommendation["recommended_date"],
                "water_volume_m3": recommendation["total_water_volume_m3"],
                "status": "CONFIRMED",
                "revision": 2,
            },
            "previous_forecast": {
                "input_fingerprint": history_fingerprint(moisture_history),
                "valid_until": "2026-07-03T00:00:00Z",
                "forecast": [],
            },
            "current_moisture_history": moisture_history,
            "calculation_at": CALCULATION_AT,
            "significance_thresholds": {
                "date_change_days": 1.0,
                "volume_change_m3": 1.0,
                "dose_change_mm": 1.0,
            },
            "mode": "simulation",
            "synthetic": True,
        })
        self.assertEqual(recalculated.status_code, 200, recalculated.text)
        recalculation = recalculated.json()["recalculation"]
        self.assertEqual(recalculation["old_plan_id"], "confirmed-plan")
        self.assertEqual(recalculation["forecast_action"]["action"], "reuse")
        self.assertEqual(self.runtime.forecast_calls, calls_before_recalculation)
        scenarios = self.client.post("/irrigation/scenarios", json={
            "calculation": self.body,
            "alternatives": {
                "no_additional_irrigation": {},
                "proposed_irrigation": {"date": "2026-07-01", "net_dose_mm": 10.0},
                "postponed_irrigation": {"date": "2026-07-02", "net_dose_mm": 10.0},
            },
        })
        self.assertEqual(scenarios.status_code, 200, scenarios.text)
        comparison = scenarios.json()["scenario_comparison"]["scenarios"]
        self.assertEqual(len(comparison), 3)
        self.assertAlmostEqual(comparison["no_additional_irrigation"]["recommended_net_dose_mm"], 96.3)
        self.assertAlmostEqual(
            comparison["no_additional_irrigation"]["simulated_application"]["water_volume_m3"],
            0.0,
        )
        self.assertAlmostEqual(comparison["proposed_irrigation"]["recommended_net_dose_mm"], 86.3)
        self.assertAlmostEqual(
            comparison["proposed_irrigation"]["recommended_water_volume_m3"],
            86.3 / .85 * 1_200 / 1_000,
        )
        self.assertAlmostEqual(
            comparison["proposed_irrigation"]["maximum_projected_deficit_mm"],
            98.9,
        )
        self.assertAlmostEqual(
            comparison["proposed_irrigation"]["simulated_application"]["water_volume_m3"],
            10.0 / .85 * 1_200 / 1_000,
        )
        self.assertAlmostEqual(comparison["postponed_irrigation"]["recommended_net_dose_mm"], 96.3)
        self.assertAlmostEqual(
            comparison["postponed_irrigation"]["recommended_water_volume_m3"],
            96.3 / .85 * 1_200 / 1_000,
        )
        self.assertAlmostEqual(
            comparison["postponed_irrigation"]["maximum_projected_deficit_mm"],
            98.9,
        )
        self.assertAlmostEqual(
            comparison["postponed_irrigation"]["simulated_application"]["water_volume_m3"],
            10.0 / .85 * 1_200 / 1_000,
        )
        self.assertIn("hypothétique", comparison["proposed_irrigation"]["explanation_fr"][0])

    def test_operational_recommendation_runs_only_after_qualified_assembly(self):
        body = _body("operational")
        body["metadata"] = {}
        qualified = {
            "readiness": {"operational_recommendation_ready": True},
            "field_rootzone_status": "qualified",
            "weather_quality": {"status": "qualified"},
        }
        with patch("ard_irrigation.api.assemble_a07_calculation_request", return_value=qualified):
            response = self.client.post("/irrigation/recommendation", json=body)
        self.assertEqual(response.status_code, 200, response.text)
        result = response.json()["recommendation"]
        self.assertEqual(result["decision"], "IRRIGATE_NOW")
        self.assertEqual(result["data_quality"]["status"], "qualified")
        self.assertFalse(result["automatic_recommendation_authorized"])
        self.assertEqual(self.runtime.forecast_calls, 1)

    def test_operational_mode_abstains_and_does_not_run_timesfm(self):
        body = _body("operational")
        response = self.client.post("/irrigation/recommendation", json=body)
        self.assertEqual(response.status_code, 200, response.text)
        result = response.json()["recommendation"]
        self.assertEqual(result["status"], "ABSTAINED")
        self.assertIn("regional_history_512_daily_observations_unavailable", result["reason_codes"])
        self.assertIn("trusted_weather_issue_at_unavailable", result["reason_codes"])
        schedule = self.client.post("/irrigation/schedule", json={
            "mode": "operational",
            "recommendation": {"decision": "IRRIGATE_NOW"},
            "available_slots": [],
            "now": CALCULATION_AT,
        })
        self.assertEqual(schedule.status_code, 200, schedule.text)
        self.assertEqual(schedule.json()["planning_proposal"]["status"], "ABSTAINED")
        self.assertEqual(self.runtime.forecast_calls, 0)

    def test_operational_mode_abstains_on_weather_received_after_calculation(self):
        body = _body("operational")
        body["calculation_request"]["weather"][0]["received_at"] = "2026-07-01T12:01:00Z"
        response = self.client.post("/irrigation/recommendation", json=body)
        self.assertEqual(response.status_code, 200, response.text)
        recommendation = response.json()["recommendation"]
        self.assertEqual(recommendation["status"], "ABSTAINED")
        self.assertIn("weather_received_after_calculation", recommendation["reason_codes"])
        self.assertEqual(self.runtime.forecast_calls, 0)

    def test_operational_mode_abstains_on_future_regional_observation(self):
        body = _body("operational")
        body["calculation_request"]["soil_moisture"][-1]["available_at"] = "2026-07-01T12:01:00Z"
        response = self.client.post("/irrigation/recommendation", json=body)
        self.assertEqual(response.status_code, 200, response.text)
        recommendation = response.json()["recommendation"]
        self.assertEqual(recommendation["status"], "ABSTAINED")
        self.assertIn("regional_history_invalid_observation", recommendation["reason_codes"])
        self.assertEqual(self.runtime.forecast_calls, 0)

    def test_input_errors_are_structured_and_french(self):
        response = self.client.post("/irrigation/forecast", json={"calculation_request": {}})
        self.assertEqual(response.status_code, 422)
        error = response.json()["error"]
        self.assertEqual(error["code"], "invalid_request")
        self.assertIn("contrat", error["message_fr"])

    def test_forecast_cache_reuses_valid_identity_and_abstains_after_expiry(self):
        class Adapter:
            def __init__(self):
                self.calls = 0
                self.last_calculation_at = None
                self.last_history_count = None

            def forecast(self, _history, *, calculation_at):
                self.calls += 1
                self.last_calculation_at = calculation_at
                self.last_history_count = len(_history)
                return {
                    "valid_until": "2026-07-03T00:00:00Z",
                    "input_fingerprint": "same-history",
                    "forecast": [],
                }

        service = IrrigationRuntime()
        adapter = Adapter()
        service._adapter = adapter
        history = _history()
        first = service.forecast(history, CALCULATION_AT)
        reused = service.forecast(history, "2026-07-02T12:00:00Z")
        expired = service.forecast(history, "2026-07-03T00:00:00Z")
        changed_cell = [dict(row) for row in history]
        changed_cell[-1]["cell_id"] = "different-cell"
        changed = service.forecast(changed_cell, "2026-07-02T12:00:00Z")
        self.assertEqual(first["cache_status"], "computed")
        self.assertEqual(reused["cache_status"], "reused")
        self.assertEqual(expired["status"], "ABSTAINED")
        self.assertEqual(changed["cache_status"], "computed")
        self.assertEqual(adapter.calls, 2)
        self.assertEqual(adapter.last_history_count, 512)


if __name__ == "__main__":
    unittest.main()

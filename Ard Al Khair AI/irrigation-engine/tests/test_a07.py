import json
import hashlib
import math
import os
import unittest
from copy import deepcopy
from datetime import date, datetime, timedelta, timezone
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import numpy as np

from ard_irrigation.a07_contracts import dashboard_contract, to_json, validate_request_context
from ard_irrigation.planning import propose_schedule
from ard_irrigation.qualification import assess_a07_freshness
from ard_irrigation.recalculation import (
    recalculate_recommendation,
    recalculate_snapshot,
    resolve_forecast_action,
)
from ard_irrigation.recommendation_engine import recommendation_from_snapshot
from ard_irrigation.scenario_comparison import compare_scenarios
from ard_irrigation.timesfm_adapter import TimesFMAdapter, history_fingerprint


UTC = timezone.utc


class FakeTimesFM:
    def __init__(self):
        self.batch_sizes = []

    def forecast(self, *, horizon, inputs):
        self.batch_sizes.append(len(inputs))
        point = np.full((len(inputs), horizon), .4, dtype=np.float64)
        full = np.zeros((len(inputs), horizon, 10), dtype=np.float64)
        full[:, :, 1] = .6
        full[:, :, 5] = .4
        full[:, :, 9] = .3
        return point, full


def regional_history():
    first = date(2024, 1, 1)
    return [{
        "observation_date": datetime.combine(first + timedelta(days=index), datetime.min.time(), UTC)
        .isoformat().replace("+00:00", "Z"),
        "available_at": datetime.combine(first + timedelta(days=index), datetime.min.time(), UTC)
        .replace(hour=1).isoformat().replace("+00:00", "Z"),
        "soil_moisture_rootzone_m3_m3": .2 + (index % 10) / 1000,
        "unit": "m3/m3",
        "source": "synthetic_smap",
        "measurement_scope": "regional",
    } for index in range(512)]


def field_snapshot():
    start = date(2026, 7, 6)
    return {
        "as_of_date": start.isoformat(),
        "decision_date": start.isoformat(),
        "moisture_source": "field_rootzone",
        "rootzone_moisture_m3_m3": .12,
        "field_capacity_m3_m3": .30,
        "wilting_point_m3_m3": .10,
        "root_depth_m": .5,
        "depletion_fraction": .4,
        "kc": 1.0,
        "crop": "synthetic_crop",
        "growth_stage": "mid_season",
        "irrigation_efficiency": .9,
        "area_m2": 1000,
        "flow_liters_per_minute": 1000,
        "irrigation_method": "drip",
        "irrigation_history": [],
        "weather": [{
            "date": (start + timedelta(days=index)).isoformat(),
            "et0_mm": 5.0,
            "effective_rain_mm": 0.0,
        } for index in range(4)],
    }


class TimesFMAdapterTests(unittest.TestCase):
    def test_model_directory_is_configurable_without_changing_frozen_protocol(self):
        with TemporaryDirectory() as temporary:
            model_dir = Path(temporary) / "external-model"
            with patch.dict(os.environ, {"ARD_TIMESFM_MODEL_DIR": str(model_dir)}):
                adapter = TimesFMAdapter(model=FakeTimesFM())
        self.assertEqual(adapter.model_directory, model_dir.resolve())
        self.assertEqual(adapter.protocol["model_directory"].split("\\")[-1],
                         "1d952420fba87f3c6dee4f240de0f1a0fbc790e3")

    def test_weight_integrity_is_checked_before_model_import_or_load(self):
        with TemporaryDirectory() as temporary:
            model_dir = Path(temporary) / "weights"
            model_dir.mkdir()
            config = b"{}"
            weights = b"expected model bytes"
            (model_dir / "config.json").write_bytes(config)
            (model_dir / "model.safetensors").write_bytes(weights)
            manifest_path = Path(temporary) / "manifest.json"
            manifest_path.write_text(json.dumps({
                "model_id": "google/timesfm-2.5-200m-pytorch",
                "model_revision": "1d952420fba87f3c6dee4f240de0f1a0fbc790e3",
                "files": {
                    "config.json": {"bytes": len(config), "sha256": hashlib.sha256(config).hexdigest()},
                    "model.safetensors": {"bytes": len(weights), "sha256": hashlib.sha256(weights).hexdigest()},
                },
            }), encoding="utf-8")
            with patch.dict(os.environ, {
                "ARD_TIMESFM_MODEL_DIR": str(model_dir),
                "ARD_TIMESFM_WEIGHTS_MANIFEST": str(manifest_path),
            }):
                adapter = TimesFMAdapter()
                adapter._verify_model_assets()
                (model_dir / "model.safetensors").write_bytes(b"corrupted")
                with patch("builtins.__import__", side_effect=AssertionError("model import occurred")):
                    with self.assertRaisesRegex(ValueError, "size mismatch"):
                        adapter._model()

    def test_forecast_fingerprint_retains_spatial_and_granule_identity(self):
        history = regional_history()
        history[-1].update({
            "cell_id": "cell-123",
            "granule_id": "granule-456",
            "spatial_resolution_m": 9000,
            "latitude": 31,
            "longitude": -7,
            "soil_moisture_surface_m3_m3": .21,
        })
        expected_fingerprint = history_fingerprint(history)
        history[-1].update({
            "spatial_resolution_m": 9000.0,
            "latitude": 31.0,
            "longitude": -7.0,
        })
        self.assertEqual(history_fingerprint(history), expected_fingerprint)
        result = TimesFMAdapter(model=FakeTimesFM()).forecast(
            history,
            calculation_at="2025-06-26T02:00:00Z",
        )
        self.assertEqual(result["input_fingerprint"], expected_fingerprint)

    def test_partial_batches_retain_requested_count_and_qualify_endpoints(self):
        model = FakeTimesFM()
        adapter = TimesFMAdapter(model=model)
        history = regional_history()
        rows = adapter.forecast_batch(
            [history for _ in range(17)],
            calculation_at="2025-06-26T02:00:00Z",
        )
        self.assertEqual(len(rows), 17)
        self.assertEqual(model.batch_sizes, [16, 1])
        forecast = rows[0]["forecast"]
        self.assertEqual([row["horizon_hours"] for row in forecast], [24, 48, 72])
        self.assertEqual(forecast[0]["valid_at"], "2025-05-27T00:00:00Z")
        self.assertEqual((forecast[0]["q10"], forecast[0]["q50"], forecast[0]["q90"]), (.4, .4, .4))
        self.assertTrue(forecast[0]["endpoint_adjusted"])
        self.assertEqual(forecast[0]["raw_q10"], .6)
        self.assertEqual(forecast[0]["raw_q90"], .3)
        self.assertEqual(forecast[0]["measurement_scope"], "regional")

    def test_rejects_bad_context_dates_units_values_and_future_availability(self):
        adapter = TimesFMAdapter(model=FakeTimesFM())
        history = regional_history()
        calculation = "2025-06-26T02:00:00Z"
        with self.assertRaises(ValueError):
            adapter.forecast(history[:-1], calculation_at=calculation)
        cases = []
        duplicate = [dict(row) for row in history]
        duplicate[10]["observation_date"] = duplicate[9]["observation_date"]
        cases.append(duplicate)
        unsorted = [dict(row) for row in history]
        unsorted[0], unsorted[1] = unsorted[1], unsorted[0]
        cases.append(unsorted)
        invalid_number = [dict(row) for row in history]
        invalid_number[4]["soil_moisture_rootzone_m3_m3"] = float("nan")
        cases.append(invalid_number)
        out_of_range = [dict(row) for row in history]
        out_of_range[4]["soil_moisture_rootzone_m3_m3"] = 1.01
        cases.append(out_of_range)
        wrong_scope = [dict(row) for row in history]
        wrong_scope[4]["measurement_scope"] = "parcel"
        cases.append(wrong_scope)
        for invalid in cases:
            with self.subTest(case=invalid[4]):
                with self.assertRaises(ValueError):
                    adapter.forecast(invalid, calculation_at=calculation)
        future = [dict(row) for row in history]
        future[-1]["available_at"] = "2025-06-26T03:00:00Z"
        with self.assertRaises(ValueError):
            adapter.forecast(future, calculation_at=calculation)
        no_utc = [dict(row) for row in history]
        no_utc[0]["observation_date"] = "2024-01-01"
        with self.assertRaises(ValueError):
            adapter.forecast(no_utc, calculation_at=calculation)


class RecommendationAndPlanningTests(unittest.TestCase):
    def test_reference_irrigation_dose_volume_and_duration(self):
        snapshot = field_snapshot()
        snapshot.update({
            "rootzone_moisture_m3_m3": .25,
            "field_capacity_m3_m3": .30,
            "wilting_point_m3_m3": .10,
            "root_depth_m": .5,
            "depletion_fraction": .2,
            "irrigation_efficiency": .8,
            "area_m2": 20_000,
            "flow_liters_per_minute": 1_000,
            "weather": [{
                "date": snapshot["as_of_date"],
                "et0_mm": 0.0,
                "effective_rain_mm": 0.0,
            }],
        })
        recommendation = recommendation_from_snapshot(snapshot, mode="simulation")
        self.assertAlmostEqual(recommendation["net_dose_mm"], 25.0)
        self.assertAlmostEqual(recommendation["gross_dose_mm"], 31.25)
        self.assertAlmostEqual(recommendation["water_volume_m3_per_ha"], 312.5)
        self.assertAlmostEqual(recommendation["total_water_volume_m3"], 625.0)
        self.assertAlmostEqual(recommendation["duration_minutes"] / 60, 10.4167, places=3)

    def test_freshness_limits_keep_observation_age_separate_from_receipt_delay(self):
        qualified = assess_a07_freshness(
            calculation_at="2026-07-01T12:00:00Z",
            weather_issued_at="2026-07-01T06:00:00Z",
            weather_received_at="2026-07-01T07:00:00Z",
            smap_observation_at="2026-06-24T12:00:00Z",
            smap_available_at="2026-06-27T12:00:00Z",
        )
        self.assertEqual(qualified["status"], "qualified")
        self.assertEqual(qualified["smap_observation_age_hours"], 168)
        self.assertEqual(qualified["smap_receipt_delay_hours"], 72)
        stale = assess_a07_freshness(
            calculation_at="2026-07-01T12:00:01Z",
            weather_issued_at="2026-07-01T06:00:00Z",
            weather_received_at="2026-07-01T07:00:00Z",
            smap_observation_at="2026-06-24T12:00:00Z",
            smap_available_at="2026-06-27T12:00:00Z",
        )
        self.assertEqual(stale["status"], "stale")
        self.assertIn("smap_observation_age_exceeds_168h", stale["stale"])

    def test_local_recommendation_does_not_promote_regional_smap_to_field_measurement(self):
        recommendation = recommendation_from_snapshot(field_snapshot(), mode="simulation")
        self.assertEqual(recommendation["decision"], "IRRIGATE_NOW")
        self.assertEqual(recommendation["priority"], "high")
        self.assertAlmostEqual(recommendation["gross_dose_mm"], 95 / .9)
        self.assertAlmostEqual(recommendation["water_volume_m3_per_ha"], 95 / .9 * 10)
        self.assertAlmostEqual(recommendation["total_water_volume_m3"], 95 / .9 * 10 * .1)
        self.assertFalse(recommendation["automatic_recommendation_authorized"])
        regional = field_snapshot()
        regional["moisture_source"] = "SMAP"
        abstention = recommendation_from_snapshot(regional, mode="simulation")
        self.assertEqual(abstention["decision"], "INSUFFICIENT_DATA")
        self.assertIsNone(abstention["gross_dose_mm"])
        no_history = field_snapshot()
        no_history.pop("irrigation_history")
        self.assertEqual(
            recommendation_from_snapshot(no_history, mode="simulation")["decision"],
            "INSUFFICIENT_DATA",
        )

    def test_scenarios_separate_hypothetical_and_actual_irrigation(self):
        snapshot = field_snapshot()
        alternatives = {
            "no_additional_irrigation": {},
            "proposed_irrigation": {"date": "2026-07-06", "net_dose_mm": 20.0},
            "postponed_irrigation": {"date": "2026-07-07", "net_dose_mm": 20.0},
        }
        result = compare_scenarios(snapshot, alternatives)["scenarios"]
        no_additional = result["no_additional_irrigation"]
        proposed = result["proposed_irrigation"]
        postponed = result["postponed_irrigation"]

        self.assertAlmostEqual(no_additional["recommended_net_dose_mm"], 95.0)
        self.assertAlmostEqual(no_additional["recommended_water_volume_m3"], 95 / .9)
        self.assertAlmostEqual(no_additional["maximum_projected_deficit_mm"], 100.0)
        self.assertEqual(no_additional["simulated_application"]["status"], "NONE")
        self.assertEqual(no_additional["simulated_application"]["net_dose_mm"], 0.0)
        self.assertEqual(no_additional["simulated_application"]["water_volume_m3"], 0.0)

        self.assertAlmostEqual(proposed["recommended_net_dose_mm"], 75.0)
        self.assertAlmostEqual(proposed["recommended_water_volume_m3"], 75 / .9)
        self.assertAlmostEqual(proposed["maximum_projected_deficit_mm"], 90.0)
        self.assertEqual(proposed["simulated_application"]["date"], "2026-07-06")
        self.assertAlmostEqual(proposed["simulated_application"]["net_dose_mm"], 20.0)
        self.assertAlmostEqual(proposed["simulated_application"]["water_volume_m3"], 20 / .9)

        self.assertAlmostEqual(postponed["recommended_net_dose_mm"], 95.0)
        self.assertAlmostEqual(postponed["recommended_water_volume_m3"], 95 / .9)
        self.assertAlmostEqual(postponed["maximum_projected_deficit_mm"], 95.0)
        self.assertEqual(postponed["simulated_application"]["date"], "2026-07-07")
        self.assertAlmostEqual(postponed["simulated_application"]["net_dose_mm"], 20.0)
        self.assertAlmostEqual(postponed["simulated_application"]["water_volume_m3"], 20 / .9)
        self.assertFalse(proposed["simulated_application"]["physical_actuation_authorized"])
        self.assertEqual(snapshot["irrigation_history"], [])
        self.assertIn("hypothétique", proposed["explanation_fr"][0])

        invalid_history = field_snapshot()
        invalid_history["irrigation_history"] = [{"date": "2026-07-06", "net_mm": 20.0}]
        blocked = compare_scenarios(invalid_history, alternatives)["scenarios"]
        self.assertEqual(blocked["proposed_irrigation"]["status"], "INSUFFICIENT_DATA")
        self.assertIn(
            "irrigation_history_not_verified_as_actual",
            blocked["proposed_irrigation"]["reason_codes"],
        )

    def test_operational_mode_abstains_without_qualified_local_inputs(self):
        result = recommendation_from_snapshot(field_snapshot(), mode="operational")
        self.assertEqual(result["decision"], "LOW_CONFIDENCE")
        self.assertIsNone(result["total_water_volume_m3"])
        qualified = {
            "status": "qualified",
            "field_rootzone_status": "qualified",
            "field_measurement_scope": "parcel",
            "weather_status": "qualified",
            "freshness_status": "qualified",
        }
        accepted = recommendation_from_snapshot(
            field_snapshot(), mode="operational", data_quality=qualified
        )
        self.assertEqual(accepted["decision"], "IRRIGATE_NOW")
        self.assertFalse(accepted["automatic_recommendation_authorized"])

    def test_schedule_uses_only_explicit_slots_and_respects_limits(self):
        recommendation = recommendation_from_snapshot(field_snapshot(), mode="simulation")
        now = datetime(2026, 7, 5, 0, tzinfo=UTC)
        slot = {
            "start_at": "2026-07-06T08:00:00Z",
            "end_at": "2026-07-06T10:00:00Z",
            "flow_rate_m3_h": 70,
        }
        proposal = propose_schedule(
            recommendation, [slot], now=now,
            constraints={"available_water_m3": 120, "max_duration_minutes": 120},
            valid_until=datetime(2026, 7, 5, 12, tzinfo=UTC),
        )
        self.assertTrue(proposal["constraints_satisfied"])
        self.assertEqual(proposal["possible_time_window"]["start_at"], slot["start_at"])
        self.assertTrue(proposal["human_confirmation_required"])
        no_slot = propose_schedule(recommendation, [], now=now)
        self.assertFalse(no_slot["constraints_satisfied"])
        self.assertIsNone(no_slot["possible_time_window"])
        delayed = propose_schedule(
            recommendation,
            [{
                "start_at": "2026-07-07T08:00:00Z",
                "end_at": "2026-07-07T10:00:00Z",
                "flow_rate_m3_h": 70,
            }],
            now=now,
            desired_window={"start_date": "2026-07-06", "end_date": "2026-07-07"},
        )
        self.assertTrue(delayed["constraints_satisfied"])
        self.assertEqual(delayed["agronomic_recommended_date"], "2026-07-06")
        self.assertEqual(delayed["recommended_date"], "2026-07-07")
        self.assertIn("slot_postponed_within_supplied_window", delayed["reason_codes"])
        past = propose_schedule(
            {**recommendation, "recommended_date": "2026-07-04"}, [slot], now=now
        )
        self.assertIn("recommended_date_is_past", past["reason_codes"])

    def test_recalculation_thresholds_are_explicit_and_plan_is_not_mutated(self):
        previous = recommendation_from_snapshot(field_snapshot(), mode="simulation")
        changed = {**previous, "recommended_date": "2026-07-08",
                   "total_water_volume_m3": previous["total_water_volume_m3"] + 20}
        plan = {"plan_id": "confirmed-1", "recommended_date": "2026-07-06",
                "water_volume_m3": previous["total_water_volume_m3"], "status": "CONFIRMED"}
        before = dict(plan)
        result = recalculate_recommendation(
            previous, changed, existing_plan=plan,
            calculation_at=datetime(2026, 7, 5, tzinfo=UTC),
            significance_thresholds={"date_change_days": 1, "volume_change_m3": 10, "dose_change_mm": 1},
        )
        self.assertTrue(result["significant_change"])
        self.assertTrue(result["revision_required"])
        self.assertEqual(plan, before)
        unchanged = recalculate_recommendation(
            previous, previous, existing_plan=plan,
            calculation_at=datetime(2026, 7, 5, tzinfo=UTC),
            significance_thresholds={"date_change_days": 1, "volume_change_m3": 10, "dose_change_mm": 1},
        )
        self.assertFalse(unchanged["significant_change"])
        with self.assertRaises(ValueError):
            recalculate_recommendation(
                previous, previous, existing_plan=plan,
                calculation_at=datetime(2026, 7, 5, tzinfo=UTC), significance_thresholds={},
            )

    def test_snapshot_recalculation_reuses_forecast_for_weather_changes_only(self):
        snapshot = field_snapshot()
        history = regional_history()
        forecast = {
            "input_fingerprint": history_fingerprint(history),
            "valid_until": "2025-06-27T00:00:00Z",
        }
        previous = recommendation_from_snapshot(snapshot, mode="simulation", forecast=forecast)
        changed = deepcopy(snapshot)
        changed["weather"][1]["effective_rain_mm"] = 20
        changed["weather"][1]["precipitation_mm"] = 20
        reused = recalculate_snapshot(
            snapshot, changed, previous, existing_plan=None, previous_forecast=forecast,
            current_moisture_history=history,
            calculation_at=datetime(2025, 6, 26, tzinfo=UTC),
            significance_thresholds={"date_change_days": 1, "volume_change_m3": 10, "dose_change_mm": 1},
        )
        self.assertEqual(reused["status"], "recalculated")
        self.assertEqual(reused["forecast_action"]["action"], "reuse")
        unchanged = recalculate_snapshot(
            snapshot, snapshot, previous, existing_plan=None, previous_forecast=forecast,
            current_moisture_history=history,
            calculation_at=datetime(2025, 6, 26, tzinfo=UTC),
            significance_thresholds={"date_change_days": 1, "volume_change_m3": 10, "dose_change_mm": 1},
        )
        self.assertEqual(unchanged["status"], "no_new_relevant_data")
        self.assertEqual(unchanged["forecast_action"]["action"], "reuse")

    def test_snapshot_recalculation_only_invokes_model_for_changed_moisture(self):
        snapshot = field_snapshot()
        history = regional_history()
        previous = recommendation_from_snapshot(snapshot, mode="simulation")
        changed_history = [dict(row) for row in history]
        changed_history[-1]["soil_moisture_rootzone_m3_m3"] += .001
        model = FakeTimesFM()
        result = recalculate_snapshot(
            snapshot, snapshot, previous, existing_plan=None, previous_forecast=None,
            current_moisture_history=changed_history,
            calculation_at=datetime(2025, 6, 26, tzinfo=UTC),
            significance_thresholds={"date_change_days": 1, "volume_change_m3": 10, "dose_change_mm": 1},
            adapter=TimesFMAdapter(model=model),
        )
        self.assertEqual(result["forecast_action"]["action"], "recompute")
        self.assertEqual(model.batch_sizes, [1])

    def test_forecast_reuse_requires_matching_identity_and_validity(self):
        history = regional_history()
        now = datetime(2025, 6, 26, tzinfo=UTC)
        fingerprint = history_fingerprint(history)
        previous = {"input_fingerprint": fingerprint, "valid_until": "2025-06-27T00:00:00Z"}
        self.assertEqual(resolve_forecast_action(previous, history, calculation_at=now)["action"], "reuse")
        changed = [dict(row) for row in history]
        changed[-1]["soil_moisture_rootzone_m3_m3"] += .001
        self.assertEqual(resolve_forecast_action(previous, changed, calculation_at=now)["action"], "recompute")
        expired = {**previous, "valid_until": "2025-06-25T00:00:00Z"}
        self.assertEqual(resolve_forecast_action(expired, history, calculation_at=now)["action"], "unavailable")

    def test_scenario_comparison_and_json_contract(self):
        snapshot = field_snapshot()
        report = compare_scenarios(snapshot, {
            "no_additional_irrigation": {},
            "proposed_irrigation": {"date": "2026-07-06", "net_dose_mm": 90},
        })
        self.assertFalse(report["probabilistic"])
        self.assertIsNone(report["water_savings_pct"])
        self.assertEqual(set(report["scenarios"]), {"no_additional_irrigation", "proposed_irrigation"})
        payload = dashboard_contract(metadata={"synthetic": True}, recommendation=report)
        encoded = to_json({**payload, "np_value": np.float32(0.5)})
        self.assertTrue(json.loads(encoded)["metadata"]["synthetic"])
        with self.assertRaises(ValueError):
            to_json({"value": math.inf})
        request = {
            "schema_version": "a07.v1",
            "context": {
                "request_id": "request-1", "farm_id": "farm-1", "parcel_id": "parcel-1",
                "crop_id": "crop-1", "latitude": 32.0, "longitude": -6.0,
                "timezone": "Africa/Casablanca", "calculation_at": "2026-07-01T12:00:00Z",
                "analysis_period_start": "2026-07-01", "analysis_period_end": "2026-07-07",
                "mode": "simulation",
            },
            "agronomy": {"root_depth_m": None},
            "soil_moisture": [],
            "weather": [],
            "irrigation_history": [],
        }
        validate_request_context(request)
        with self.assertRaises(ValueError):
            validate_request_context({**request, "context": {**request["context"], "mode": "live"}})


if __name__ == "__main__":
    unittest.main()

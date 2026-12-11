import json
import unittest
from pathlib import Path

from ard_irrigation.agronomy import water_recommendation
from ard_irrigation.decision import _application
from ard_irrigation.qualification import rootzone_state
from scripts.a07_acceptance_scenarios import run_scenarios


class A07AcceptanceScenarioTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.results = {item["id"]: item for item in run_scenarios()}

    def _assert_scenario_passes(self, scenario_id):
        result = self.results[scenario_id]
        self.assertEqual(result["test_status"], "PASS", result)
        self.assertTrue(all(item["passed"] for item in result["assertions"]), result)

    def test_s01_wet_soil(self):
        self._assert_scenario_passes("S01")

    def test_s02_deficit_requires_irrigation(self):
        self._assert_scenario_passes("S02")

    def test_s03_forecast_rain_postpones(self):
        self._assert_scenario_passes("S03")

    def test_s04_new_conditions_advance_date(self):
        self._assert_scenario_passes("S04")

    def test_s05_missing_agronomic_inputs_abstain(self):
        self._assert_scenario_passes("S05")

    def test_s06_stale_weather_abstains(self):
        self._assert_scenario_passes("S06")

    def test_s07_stale_satellite_observation_is_flagged(self):
        self._assert_scenario_passes("S07")

    def test_s08_regional_smap_is_not_field_measurement(self):
        self._assert_scenario_passes("S08")

    def test_s09_missing_irrigation_history_abstains(self):
        self._assert_scenario_passes("S09")

    def test_s10_no_slot_is_not_invented(self):
        self._assert_scenario_passes("S10")

    def test_s11_unchanged_recalculation(self):
        self._assert_scenario_passes("S11")

    def test_s12_revision_requires_confirmation_and_preserves_plan(self):
        self._assert_scenario_passes("S12")

    def test_s13_independent_scenario_comparison(self):
        self._assert_scenario_passes("S13")

    def test_s14_invalid_application_inputs_are_rejected(self):
        self._assert_scenario_passes("S14")

    def test_s15_forecast_does_not_authorize_operation(self):
        self._assert_scenario_passes("S15")

    def test_confirmed_plan_is_not_counted_as_completed_irrigation(self):
        self._assert_scenario_passes("S09_ACTUALITY_GUARD")

    def test_demo_marks_weather_kinds_and_separates_field_measurement(self):
        example = Path(__file__).resolve().parents[1] / "examples" / "a07_synthetic_demo.json"
        payload = json.loads(example.read_text(encoding="utf-8"))
        current = payload["current_conditions"]
        field_measurement = current["parcel_rootzone_measurement"]
        self.assertTrue(payload["metadata"]["synthetic"])
        self.assertEqual(field_measurement["measurement_scope"], "parcel")
        self.assertEqual(field_measurement["unit"], "m3/m3")
        self.assertIn("temperature_c", current)
        self.assertIn("relative_humidity_pct", current)
        self.assertTrue(all(row["measurement_scope"] == "regional"
                            for row in payload["soil_moisture_history"]))
        self.assertEqual({row["kind"] for row in payload["precipitation_series"]},
                         {"observation", "forecast"})
        self.assertFalse(payload["recommendation"]["automatic_recommendation_authorized"])

    def test_independent_fao56_and_application_reference_values(self):
        taw, opening_deficit = rootzone_state(.30, .10, .60, .25)
        raw = .40 * taw
        self.assertAlmostEqual(taw, 120.0)
        self.assertAlmostEqual(opening_deficit, 30.0)
        self.assertAlmostEqual(raw, 48.0)

        gross, volume_liters, duration_minutes = _application(
            net=25.0, efficiency=.8, area=20_000.0, flow=1_000.0,
        )
        self.assertAlmostEqual(gross, 31.25)
        self.assertAlmostEqual(gross * 10, 312.5)
        self.assertAlmostEqual(volume_liters / 1000, 625.0)
        self.assertAlmostEqual(duration_minutes / 60, 10.4166666667, places=9)

        snapshot = {
            "as_of_date": "2026-07-06", "moisture_source": "field_rootzone",
            "rootzone_moisture_m3_m3": .25, "field_capacity_m3_m3": .30,
            "wilting_point_m3_m3": .10, "root_depth_m": .60,
            "depletion_fraction": .40, "kc": 1.2, "irrigation_efficiency": .8,
            "area_m2": 20_000, "flow_liters_per_minute": 1_000,
            "weather": [{"date": "2026-07-06", "et0_mm": 5.0,
                         "precipitation_mm": 10.0, "runoff_mm": 2.0,
                         "effective_rain_mm": 8.0}],
            "irrigation_history": [],
        }
        result = water_recommendation(snapshot).data
        self.assertAlmostEqual(result["water_needs"][0]["etc_mm"], 6.0)
        balance = result["water_needs"][0]["water_balance"]["fields"]
        self.assertAlmostEqual(balance["infiltrated_rain"]["value"], 8.0)
        self.assertAlmostEqual(balance["standard_et"]["value"], 6.0)
        self.assertAlmostEqual(balance["total_infiltrated_inputs"]["value"], 8.0)
        self.assertAlmostEqual(balance["residual"]["value"], 0.0)

        with self.assertRaises(ValueError):
            water_recommendation({
                **snapshot,
                "weather": [{"date": "2026-07-06", "et0_mm": 5.0,
                             "precipitation_mm": 10.0, "runoff_mm": 1.0,
                             "effective_rain_mm": 8.0}],
            })


if __name__ == "__main__":
    unittest.main()

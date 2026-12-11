import unittest
from datetime import datetime, time, timedelta, timezone
from urllib.error import URLError
from unittest.mock import Mock

from ard_irrigation.a08_data_assembly import (
    assemble_a07_calculation_request,
    map_open_meteo_to_a07,
)
from ard_irrigation.recommendation_engine import recommendation_from_snapshot
from ard_irrigation.weather import (
    CURRENT,
    DAILY,
    HOURLY,
    OpenMeteoProvider,
    Point,
    WeatherError,
    WeatherNormalizer,
    WeatherValidator,
    expected_unit,
)


UTC = timezone.utc
CALCULATION_AT = datetime(2026, 7, 1, 12, tzinfo=UTC)
CALCULATION_ISO = CALCULATION_AT.isoformat().replace("+00:00", "Z")


def history_contract():
    return {
        "compatibility_status": "verified",
        "product_id": "SPL4SMGP",
        "product_version": "008",
        "source": "SPL4SMGP.008",
        "cell_id": "fixture-cell",
        "spatial_resolution_m": 9000,
        "latitude": 31.5,
        "longitude": -8.0,
        "temporal_resolution": "daily",
        "daily_aggregation_method": "fixture-qualified-daily-series",
        "development_contract_id": "fixture-a06-daily-contract",
    }


def regional_history():
    first = CALCULATION_AT.date() - timedelta(days=511)
    rows = []
    for index in range(512):
        observed = datetime.combine(first + timedelta(days=index), time.min, UTC)
        rows.append({
            "observation_date": observed.isoformat().replace("+00:00", "Z"),
            "available_at": (observed + timedelta(hours=1)).isoformat().replace("+00:00", "Z"),
            "soil_moisture_rootzone_m3_m3": .2,
            "unit": "m3/m3",
            "source": "SPL4SMGP.008",
            "measurement_scope": "regional",
            "quality": "qualified",
            "spatial_resolution_m": 9000,
            "cell_id": "fixture-cell",
            "latitude": 31.5,
            "longitude": -8.0,
            "granule_id": f"fixture-granule-{index}",
            "provenance": "synthetic test fixture; not operational data",
        })
    return rows


def local_measurement():
    return {
        "observation_date": "2026-07-01T08:00:00Z",
        "available_at": "2026-07-01T08:05:00Z",
        "soil_moisture_rootzone_m3_m3": .2,
        "unit": "m3/m3",
        "source": "synthetic_local_sensor",
        "quality": "qualified",
        "measurement_scope": "parcel",
        "parcel_id": "parcel-1",
        "provenance": "synthetic fixture only",
    }


def weather_record():
    return {
        "kind": "forecast",
        "issue_at": "2026-07-01T10:00:00Z",
        "valid_at": "2026-07-01T13:00:00Z",
        "received_at": "2026-07-01T11:30:00Z",
        "source": "Open-Meteo",
        "temperature_c": 25.0,
        "relative_humidity_pct": 40.0,
        "wind_speed_m_s": 2.0,
        "solar_radiation_mj_m2": .36,
        "precipitation_mm": 0.0,
        "reference_evapotranspiration_mm": .1,
        "quality": "fresh",
        "provenance": "synthetic hourly forecast fixture",
    }


def request_context():
    return {
        "request_id": "synthetic-request",
        "farm_id": "farm-1",
        "parcel_id": "parcel-1",
        "crop_id": "crop-1",
        "latitude": 31.5,
        "longitude": -8.0,
        "timezone": "Africa/Casablanca",
        "calculation_at": CALCULATION_ISO,
        "analysis_period_start": "2026-07-01",
        "analysis_period_end": "2026-07-02",
        "mode": "operational",
    }


def agronomic_inputs():
    return {
        "crop_type": "synthetic crop",
        "growth_stage": "synthetic stage",
        "soil_type": "synthetic soil",
        "field_capacity_m3_m3": .3,
        "permanent_wilting_point_m3_m3": .1,
        "root_depth_m": .5,
        "depletion_fraction": .4,
        "crop_coefficient": 1.0,
        "area_ha": 1.0,
        "irrigation_method": "drip",
        "irrigation_efficiency": .8,
        "flow_rate_m3_h": 10.0,
        "irrigation_constraints": {},
    }


def assemble(**changes):
    values = {
        "context": request_context(),
        "agronomy": agronomic_inputs(),
        "regional_history": regional_history(),
        "regional_history_contract": history_contract(),
        "field_rootzone_measurement": local_measurement(),
        "weather_records": [weather_record()],
        "irrigation_history": [],
        "irrigation_history_verified": True,
    }
    values.update(changes)
    return assemble_a07_calculation_request(**values)


def open_meteo_envelope(now=CALCULATION_AT, *, timezone_name="UTC", response_timezone="GMT"):
    point = Point("fixture", 31.5, -8.0, timezone_name)
    current_time = int(now.timestamp())
    hourly_times = [current_time + index * 3600 for index in range(168)]
    local_zone = UTC
    daily_start = datetime.fromtimestamp(hourly_times[0], UTC).astimezone(local_zone).replace(
        hour=0, minute=0, second=0, microsecond=0
    )
    daily_times = [int((daily_start + timedelta(days=index)).timestamp()) for index in range(7)]

    def values(keys, count):
        return {key: ([20.0] * count if key != "weather_code" else [1] * count) for key in keys}

    current = {
        key: (1 if key == "weather_code" else 20.0)
        for key in CURRENT
    }
    current["time"] = current_time
    hourly = values(HOURLY, len(hourly_times))
    hourly["time"] = hourly_times
    daily = values(DAILY, len(daily_times))
    daily["time"] = daily_times
    daily["temperature_2m_min"] = [10.0] * 7
    daily["temperature_2m_max"] = [25.0] * 7
    payload = {
        "latitude": 31.5,
        "longitude": -8.0,
        "timezone": response_timezone,
        "timezone_abbreviation": "GMT",
        "utc_offset_seconds": 0,
        "generationtime_ms": 1.0,
        "current": current,
        "hourly": hourly,
        "daily": daily,
    }
    for section, keys in (("current", CURRENT), ("hourly", HOURLY), ("daily", DAILY)):
        payload[section + "_units"] = {
            key: expected_unit(key, section) for key in keys
        } | {"time": "unixtime"}
    return point, {
        "payload": payload,
        "point": {
            "id": point.id, "latitude": point.latitude, "longitude": point.longitude,
            "timezone": point.timezone,
        },
        "source": "Open-Meteo",
        "retrieved_at": now.isoformat(),
        "received_at": now.isoformat(),
        "http_status": 200,
        "mode": "live",
    }


class A08RegionalHistoryTests(unittest.TestCase):
    def test_exact_512_daily_history_is_qualified_without_touching_model_weights(self):
        result = assemble()
        self.assertTrue(result["readiness"]["regional_forecast_ready"])
        self.assertEqual(len(result["calculation_request"]["soil_moisture"]), 512)
        self.assertEqual(result["calculation_request"]["schema_version"], "a07.v1")
        self.assertEqual(result["calculation_request"]["soil_moisture"][-1]["cell_id"], "fixture-cell")
        self.assertEqual(result["regional_history_quality"]["contract"]["daily_aggregation_method"],
                         "fixture-qualified-daily-series")

    def test_incomplete_and_missing_day_histories_are_blocked_not_interpolated(self):
        rows = regional_history()
        result = assemble(regional_history=rows[:-1])
        self.assertFalse(result["readiness"]["regional_forecast_ready"])
        self.assertEqual(result["calculation_request"]["soil_moisture"], [])
        self.assertIn("regional_history_not_512", result["readiness"]["abstention_reasons"])
        missing_day = regional_history()
        for row in missing_day[201:]:
            observed = datetime.fromisoformat(row["observation_date"].replace("Z", "+00:00"))
            available = datetime.fromisoformat(row["available_at"].replace("Z", "+00:00"))
            row["observation_date"] = (observed + timedelta(days=1)).isoformat().replace("+00:00", "Z")
            row["available_at"] = (available + timedelta(days=1)).isoformat().replace("+00:00", "Z")
        result = assemble(regional_history=missing_day)
        self.assertIn("regional_history_not_consecutive", result["readiness"]["abstention_reasons"])

    def test_duplicate_day_and_incompatible_cell_are_blocked(self):
        duplicate = regional_history()
        duplicate[20]["observation_date"] = duplicate[19]["observation_date"]
        result = assemble(regional_history=duplicate)
        self.assertIn("regional_history_duplicate_dates", result["readiness"]["abstention_reasons"])
        incompatible = regional_history()
        incompatible[20]["cell_id"] = "other-cell"
        result = assemble(regional_history=incompatible)
        self.assertIn("regional_history_invalid_observation", result["readiness"]["abstention_reasons"])

    def test_stale_or_not_yet_available_history_is_blocked(self):
        stale_context = request_context()
        stale_context["calculation_at"] = "2026-07-10T12:00:00Z"
        result = assemble(context=stale_context)
        self.assertIn("regional_history_stale", result["readiness"]["abstention_reasons"])
        future = regional_history()
        future[-1]["available_at"] = "2026-07-01T13:00:00Z"
        result = assemble(regional_history=future)
        self.assertIn("regional_history_invalid_observation", result["readiness"]["abstention_reasons"])

    def test_unverified_product_or_daily_aggregation_blocks_history(self):
        contract = history_contract()
        contract["compatibility_status"] = "not_demonstrated"
        result = assemble(regional_history_contract=contract)
        self.assertIn("regional_history_contract_unverified", result["readiness"]["abstention_reasons"])
        contract = history_contract()
        contract["source"] = "another-product"
        result = assemble(regional_history_contract=contract)
        self.assertIn("regional_history_contract_unverified", result["readiness"]["abstention_reasons"])

    def test_nasa_unavailable_is_reported_as_a_blocker(self):
        result = assemble(regional_history=[], regional_history_contract=None)
        self.assertEqual(result["regional_history_quality"]["status"], "blocked")
        self.assertIn("regional_history_unavailable", result["readiness"]["abstention_reasons"])


class A08WeatherTests(unittest.TestCase):
    def test_gmt_utc_equivalence_requires_zero_offsets_across_validity_times(self):
        _, envelope = open_meteo_envelope()
        current, forecast = WeatherNormalizer().normalize(envelope, CALCULATION_AT)
        self.assertEqual(current.data["timezone"], "UTC")
        self.assertIsNone(forecast.timestamps["issue_at"])
        self.assertEqual(forecast.timestamps["received_at"], CALCULATION_ISO)
        self.assertEqual(forecast.timestamps["calculation_at"], CALCULATION_ISO)
        _, incompatible_envelope = open_meteo_envelope(
            timezone_name="Europe/London", response_timezone="GMT"
        )
        with self.assertRaises(WeatherError):
            WeatherNormalizer().normalize(incompatible_envelope, CALCULATION_AT)

    def test_open_meteo_hourly_fields_keep_current_separate_and_convert_radiation(self):
        _, envelope = open_meteo_envelope()
        current, forecast = WeatherNormalizer().normalize(envelope, CALCULATION_AT)
        assembled = map_open_meteo_to_a07(current, forecast, calculation_at=CALCULATION_AT)
        self.assertEqual(assembled["current_conditions"]["kind"], "model_estimate")
        self.assertEqual(assembled["current_conditions"]["issue_at"], None)
        self.assertTrue(assembled["weather_records"])
        self.assertEqual(assembled["weather_records"][0]["kind"], "forecast")
        self.assertEqual(assembled["weather_records"][0]["issue_at"], None)
        self.assertAlmostEqual(assembled["weather_records"][0]["solar_radiation_mj_m2"], .072)

    def test_wrong_units_and_forecast_received_after_calculation_are_rejected(self):
        _, envelope = open_meteo_envelope()
        envelope["payload"]["hourly_units"]["temperature_2m"] = "F"
        with self.assertRaises(WeatherError):
            WeatherValidator().validate(envelope, CALCULATION_AT)
        future_received = weather_record()
        future_received["received_at"] = "2026-07-01T12:01:00Z"
        result = assemble(weather_records=[future_received])
        self.assertIn("weather_received_after_calculation", result["readiness"]["abstention_reasons"])

    def test_missing_issue_time_and_unavailable_provider_block_strict_use(self):
        missing_issue = weather_record()
        missing_issue["issue_at"] = None
        result = assemble(weather_records=[missing_issue])
        self.assertIn("weather_issue_at_missing", result["readiness"]["abstention_reasons"])
        stale_issue = weather_record()
        stale_issue["issue_at"] = "2026-07-01T03:00:00Z"
        result = assemble(weather_records=[stale_issue])
        self.assertIn("weather_issue_stale", result["readiness"]["abstention_reasons"])
        future_issue = weather_record()
        future_issue["issue_at"] = "2026-07-01T13:00:00Z"
        result = assemble(weather_records=[future_issue])
        self.assertIn("weather_issue_after_calculation", result["readiness"]["abstention_reasons"])
        result = assemble(weather_records=[])
        self.assertIn("weather_source_unavailable", result["readiness"]["abstention_reasons"])

    def test_provider_unavailability_is_explicit(self):
        provider = OpenMeteoProvider(
            attempts=1, opener=Mock(side_effect=URLError("offline fixture")), sleeper=lambda _: None
        )
        with self.assertRaises(WeatherError):
            provider.fetch(Point("fixture", 31.5, -8.0, "UTC"))


class A08AssemblyBoundaryTests(unittest.TestCase):
    def test_local_measurement_is_separate_and_required_for_recommendation(self):
        result = assemble(field_rootzone_measurement=None)
        self.assertTrue(result["readiness"]["regional_forecast_ready"])
        self.assertFalse(result["readiness"]["operational_recommendation_ready"])
        self.assertEqual(result["calculation_request"]["soil_moisture"][-1]["measurement_scope"],
                         "regional")
        self.assertIsNone(result["field_rootzone_measurement"])
        self.assertFalse(result["readiness"]["automatic_actuation_authorized"])
        self.assertTrue(result["readiness"]["human_confirmation_required"])
        self.assertIn("field_rootzone_measurement_required",
                      result["readiness"]["abstention_reasons"])

    def test_regional_forecast_does_not_authorize_automatic_decision(self):
        result = assemble(
            field_rootzone_measurement=None,
            weather_records=[{**weather_record(), "issue_at": None}],
        )
        self.assertTrue(result["readiness"]["regional_forecast_ready"])
        self.assertFalse(result["readiness"]["operational_recommendation_ready"])
        self.assertFalse(result["readiness"]["automatic_actuation_authorized"])
        self.assertEqual(result["calculation_request"]["schema_version"], "a07.v1")

    def test_missing_or_invalid_agronomy_and_unverified_irrigation_history_are_blockers(self):
        agronomy = agronomic_inputs()
        agronomy["flow_rate_m3_h"] = 0
        result = assemble(agronomy=agronomy, irrigation_history_verified=False)
        self.assertIn("agronomic_inputs_invalid", result["readiness"]["abstention_reasons"])
        self.assertIn("irrigation_history_unavailable", result["readiness"]["abstention_reasons"])
        self.assertFalse(result["readiness"]["operational_recommendation_ready"])
        result = assemble(irrigation_history=[None])
        self.assertIn("irrigation_history_invalid", result["readiness"]["abstention_reasons"])

    def test_a07_recommendation_explanations_and_warnings_are_french(self):
        snapshot = {
            "as_of_date": "2026-07-01",
            "decision_date": "2026-07-01",
            "moisture_source": "field_rootzone",
            "crop": "synthetic crop",
            "growth_stage": "synthetic stage",
            "rootzone_moisture_m3_m3": .12,
            "field_capacity_m3_m3": .3,
            "wilting_point_m3_m3": .1,
            "root_depth_m": .5,
            "depletion_fraction": .4,
            "kc": 1.0,
            "irrigation_efficiency": .8,
            "area_m2": 1000,
            "flow_liters_per_minute": 100,
            "irrigation_history": [],
            "weather": [{
                "date": "2026-07-01", "et0_mm": 5.0, "effective_rain_mm": 0.0,
            }],
        }
        result = recommendation_from_snapshot(snapshot, mode="simulation")
        human_text = " ".join(result["explanation_fr"] + result["warnings"])
        self.assertNotIn("Opening depletion", human_text)
        self.assertNotIn("Projected depletion", human_text)
        self.assertNotIn("coverage", human_text.lower())
        self.assertIn("réserve", human_text.lower())
        self.assertFalse(result["automatic_recommendation_authorized"])


if __name__ == "__main__":
    unittest.main()

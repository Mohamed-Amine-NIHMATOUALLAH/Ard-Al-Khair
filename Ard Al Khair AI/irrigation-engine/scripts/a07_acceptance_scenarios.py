"""Reproduce the A07-R synthetic acceptance cases without external data."""
from __future__ import annotations

from datetime import date, datetime, time, timedelta, timezone
import json
import math
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "src"))

from ard_irrigation.planning import propose_schedule
from ard_irrigation.qualification import assess_a07_freshness
from ard_irrigation.recalculation import recalculate_recommendation, recalculate_snapshot
from ard_irrigation.recommendation_engine import recommendation_from_snapshot
from ard_irrigation.scenario_comparison import compare_scenarios
from ard_irrigation.timesfm_adapter import PROTOCOL_SHA256

UTC = timezone.utc
NOW = datetime(2026, 7, 8, 12, tzinfo=UTC)
OPENING_DAY = date(2026, 7, 8)
THRESHOLDS = {"date_change_days": 1, "volume_change_m3": 25, "dose_change_mm": 5}


def _snapshot(theta=.12, *, rain=0.0, days=4):
    return {
        "as_of_date": OPENING_DAY.isoformat(),
        "decision_date": OPENING_DAY.isoformat(),
        "calculation_at": NOW.isoformat(),
        "moisture_source": "field_rootzone",
        "rootzone_moisture_m3_m3": theta,
        "field_capacity_m3_m3": .30,
        "wilting_point_m3_m3": .10,
        "root_depth_m": .50,
        "depletion_fraction": .40,
        "kc": 1.0,
        "crop": "synthetic_crop",
        "growth_stage": "mid_season",
        "irrigation_efficiency": .80,
        "area_m2": 20_000,
        "flow_liters_per_minute": 1_000,
        "irrigation_method": "drip",
        "parcel_id": "synthetic-parcel",
        "irrigation_history": [],
        "weather": [
            {
                "date": (OPENING_DAY + timedelta(days=index)).isoformat(),
                "et0_mm": 5.0,
                "precipitation_mm": rain if index == 0 else 0.0,
                "effective_rain_mm": rain if index == 0 else 0.0,
            }
            for index in range(days)
        ],
    }


def _entry(name, inputs, expected, actual, assertions):
    checks = [
        {"assertion": label, "passed": bool(passed), "observed": value}
        for label, passed, value in assertions
    ]
    return {
        "id": name,
        "synthetic": True,
        "inputs": inputs,
        "expected": expected,
        "obtained": actual,
        "assertions": checks,
        "test_status": "PASS" if all(item["passed"] for item in checks) else "FAIL",
    }


def run_scenarios():
    rows = {}

    rec = recommendation_from_snapshot(_snapshot(theta=.28))
    rows["S01"] = _entry("S01", {"field_moisture": .28, "rain_mm": 0},
        {"decision": "NO_IRRIGATION"}, {"decision": rec["decision"]},
        [("wet profile stays below RAW", rec["decision"] == "NO_IRRIGATION", rec["decision"])])

    dry = _snapshot()
    rec = recommendation_from_snapshot(dry)
    rows["S02"] = _entry("S02", {"field_moisture": .12, "rain_mm": 0},
        {"decision": "IRRIGATE_NOW", "priority": "high"},
        {"decision": rec["decision"], "priority": rec["priority"]},
        [("dry profile reaches RAW", rec["decision"] == "IRRIGATE_NOW", rec["decision"]),
         ("priority is high", rec["priority"] == "high", rec["priority"])])

    rainy = _snapshot(rain=80)
    plan = {"plan_id": "synthetic-plan", "recommended_date": OPENING_DAY.isoformat(),
            "water_volume_m3": 100, "status": "CONFIRMED"}
    rec = recommendation_from_snapshot(rainy, existing_plan=plan)
    rows["S03"] = _entry("S03", {"field_moisture": .12, "forecast_effective_rain_mm": 80,
        "existing_plan": "CONFIRMED"}, {"decision": "POSTPONE_IRRIGATION"},
        {"decision": rec["decision"]},
        [("forecast rain avoids RAW and proposes postponement",
          rec["decision"] == "POSTPONE_IRRIGATION", rec["decision"]),
         ("revision does not authorize actuation", not rec["automatic_recommendation_authorized"],
          rec["automatic_recommendation_authorized"])])

    old = recommendation_from_snapshot(_snapshot(theta=.26))
    new = recommendation_from_snapshot(_snapshot(theta=.23))
    advanced = date.fromisoformat(new["recommended_date"]) < date.fromisoformat(old["recommended_date"])
    rows["S04"] = _entry("S04", {"old_field_moisture": .26, "new_field_moisture": .23},
        {"new_date_precedes_old_date": True},
        {"old_date": old["recommended_date"], "new_date": new["recommended_date"], "advanced": advanced},
        [("newly drier state advances the technical date", advanced,
          {"old": old["recommended_date"], "new": new["recommended_date"]})])

    missing = _snapshot()
    missing["kc"] = None
    rec = recommendation_from_snapshot(missing)
    rows["S05"] = _entry("S05", {"kc": None},
        {"decision": "INSUFFICIENT_DATA"}, {"decision": rec["decision"],
        "reasons": rec["reason_codes"]},
        [("missing Kc abstains", rec["decision"] == "INSUFFICIENT_DATA", rec["decision"])])

    stale_weather = assess_a07_freshness(
        calculation_at=NOW, weather_issued_at=NOW - timedelta(hours=7),
        weather_received_at=NOW - timedelta(minutes=30),
        smap_observation_at=NOW - timedelta(hours=24),
        smap_available_at=NOW - timedelta(hours=23),
    )
    rec = recommendation_from_snapshot(_snapshot(), mode="operational", data_quality={
        "status": stale_weather["status"], "field_rootzone_status": "qualified",
        "field_measurement_scope": "parcel", "weather_status": stale_weather["status"],
        "freshness_status": stale_weather["status"],
    })
    rows["S06"] = _entry("S06", {"weather_issue_age_hours": 7, "receipt_age_minutes": 30},
        {"freshness": "stale", "decision": "LOW_CONFIDENCE"},
        {"freshness": stale_weather["status"], "decision": rec["decision"]},
        [("stale forecast is rejected", stale_weather["status"] == "stale", stale_weather["stale"]),
         ("operational recommendation abstains", rec["decision"] == "LOW_CONFIDENCE", rec["decision"])])

    stale_smap = assess_a07_freshness(
        calculation_at=NOW, weather_issued_at=NOW - timedelta(hours=1),
        weather_received_at=NOW - timedelta(minutes=20),
        smap_observation_at=NOW - timedelta(hours=169),
        smap_available_at=NOW - timedelta(hours=100),
    )
    rows["S07"] = _entry("S07", {"smap_observation_age_hours": 169,
        "smap_receipt_delay_hours": 69}, {"freshness": "stale"},
        {"freshness": stale_smap["status"], "stale_reasons": stale_smap["stale"]},
        [("stale satellite observation is flagged", stale_smap["status"] == "stale"
          and "smap_observation_age_exceeds_168h" in stale_smap["stale"], stale_smap["stale"])])

    regional = _snapshot()
    regional["moisture_source"] = "SMAP"
    rec = recommendation_from_snapshot(regional)
    rows["S08"] = _entry("S08", {"regional_smap_only": True},
        {"decision": "INSUFFICIENT_DATA"}, {"decision": rec["decision"],
        "reasons": rec["reason_codes"]},
        [("regional SMAP does not substitute for field measurement",
          rec["decision"] == "INSUFFICIENT_DATA", rec["decision"])])

    no_history = _snapshot()
    del no_history["irrigation_history"]
    rec = recommendation_from_snapshot(no_history)
    rows["S09"] = _entry("S09", {"irrigation_history": "missing"},
        {"decision": "INSUFFICIENT_DATA"}, {"decision": rec["decision"],
        "reasons": rec["reason_codes"]},
        [("missing actual history abstains", rec["decision"] == "INSUFFICIENT_DATA",
          rec["reason_codes"])])

    no_slot = propose_schedule(
        recommendation_from_snapshot(_snapshot()), [],
        now=datetime.combine(OPENING_DAY - timedelta(days=1), time(12), UTC),
    )
    rows["S10"] = _entry("S10", {"available_slots": []},
        {"constraints_satisfied": False, "reason": "no_explicit_compatible_slot"},
        {"constraints_satisfied": no_slot["constraints_satisfied"],
         "reason": no_slot["reason_codes"]},
        [("empty slot list cannot invent a time", not no_slot["constraints_satisfied"]
          and "no_explicit_compatible_slot" in no_slot["reason_codes"], no_slot["reason_codes"])])

    rec = recommendation_from_snapshot(_snapshot())
    unchanged = recalculate_snapshot(
        _snapshot(), _snapshot(), rec, existing_plan=None, previous_forecast=None,
        current_moisture_history=None, calculation_at=NOW, significance_thresholds=THRESHOLDS,
    )
    rows["S11"] = _entry("S11", {"inputs_changed": False},
        {"status": "no_new_relevant_data", "significant_change": False},
        {"status": unchanged["status"], "significant_change": unchanged["significant_change"]},
        [("unchanged snapshot reuses recommendation", unchanged["status"] == "no_new_relevant_data",
          unchanged["status"]),
         ("no revision is significant", not unchanged["significant_change"],
          unchanged["significant_change"])])

    old_rec = {**rec, "recommendation_id": "old", "recommended_date": OPENING_DAY.isoformat(),
               "total_water_volume_m3": 100, "net_dose_mm": 20, "gross_dose_mm": 25}
    new_rec = {**old_rec, "recommendation_id": "new",
               "recommended_date": (OPENING_DAY + timedelta(days=2)).isoformat(),
               "total_water_volume_m3": 180, "net_dose_mm": 30, "gross_dose_mm": 37.5}
    confirmed_plan = {"plan_id": "confirmed", "recommended_date": old_rec["recommended_date"],
                      "water_volume_m3": old_rec["total_water_volume_m3"], "status": "CONFIRMED"}
    before = dict(confirmed_plan)
    revision = recalculate_recommendation(old_rec, new_rec, existing_plan=confirmed_plan,
        calculation_at=NOW, significance_thresholds=THRESHOLDS)
    rows["S12"] = _entry("S12", {"old_plan_status": "CONFIRMED", "new_date": new_rec["recommended_date"],
        "new_volume_m3": new_rec["total_water_volume_m3"]},
        {"revision_required": True, "human_confirmation_required": True, "old_plan_unchanged": True},
        {"revision_required": revision["revision_required"],
         "human_confirmation_required": revision["human_confirmation_required"],
         "previous_date": revision["previous_date"], "proposed_date": revision["proposed_date"],
         "previous_volume_m3": revision["previous_volume_m3"],
         "proposed_volume_m3": revision["proposed_volume_m3"],
         "reason_codes": revision["reason_codes"], "old_plan_unchanged": confirmed_plan == before},
        [("significant revision requires confirmation", revision["revision_required"]
          and revision["human_confirmation_required"], revision["reason_codes"]),
         ("existing plan is not mutated", confirmed_plan == before, confirmed_plan)])

    comparison = compare_scenarios(_snapshot(), {
        "no_additional_irrigation": {},
        "proposed_irrigation": {"date": OPENING_DAY.isoformat(), "net_dose_mm": 25},
        "postponed_irrigation": {"date": (OPENING_DAY + timedelta(days=1)).isoformat(),
                                 "net_dose_mm": 25},
    })
    required = {"no_additional_irrigation", "proposed_irrigation", "postponed_irrigation"}
    rows["S13"] = _entry("S13", {"scenarios": sorted(required)},
        {"all_scenarios_present": True, "probabilistic": False},
        {"scenario_names": sorted(comparison["scenarios"]),
         "probabilistic": comparison["probabilistic"], "yield_effect": comparison["yield_effect"]},
        [("all three specified balances are compared", set(comparison["scenarios"]) == required,
          sorted(comparison["scenarios"])),
         ("comparison claims no probability or yield effect", not comparison["probabilistic"]
          and comparison["yield_effect"] is None, comparison["yield_effect"])])

    invalids = []
    for field, value in (("flow_liters_per_minute", 0), ("irrigation_efficiency", 1.1), ("area_m2", 0)):
        candidate = _snapshot()
        candidate[field] = value
        try:
            recommendation_from_snapshot(candidate)
        except ValueError as exc:
            invalids.append({"field": field, "rejected": True, "error": str(exc)})
        else:
            invalids.append({"field": field, "rejected": False, "error": None})
    rows["S14"] = _entry("S14", {"invalid_values": [item["field"] for item in invalids]},
        {"all_invalid_values_rejected": True}, {"cases": invalids},
        [("zero flow, invalid efficiency and zero area are rejected",
          all(item["rejected"] for item in invalids), invalids)])

    demo = json.loads((ROOT / "examples" / "a07_synthetic_demo.json").read_text(encoding="utf-8"))
    forecast_rows = demo["soil_moisture_forecast"]
    model_info = demo["model_information"]
    forecast = {
        "model_id": model_info["model_id"],
        "protocol_sha256": model_info["protocol_sha256"],
        "forecast": forecast_rows,
        "limits": demo["limitations"],
    }
    operational = recommendation_from_snapshot(_snapshot(), mode="operational", forecast=forecast)
    numeric = all(math.isfinite(row[key]) for row in forecast_rows for key in ("q10", "q50", "q90"))
    frozen_model = (
        model_info["model_id"] == "google/timesfm-2.5-200m-pytorch"
        and model_info["protocol_sha256"] == PROTOCOL_SHA256
        and model_info["context_days"] == 512
        and model_info["horizons_hours"] == [24, 48, 72]
    )
    rows["S15"] = _entry("S15", {"forecast_provider": "local frozen TimesFM weights",
        "forecast_numeric": numeric}, {"decision": "LOW_CONFIDENCE",
        "automatic_recommendation_authorized": False},
        {"model_id": model_info["model_id"],
         "forecast_horizons_hours": [row["horizon_hours"] for row in forecast_rows],
         "decision": operational["decision"],
         "automatic_recommendation_authorized": operational["automatic_recommendation_authorized"],
         "reason_codes": operational["reason_codes"]},
        [("three numeric forecast horizons are available", numeric
          and [row["horizon_hours"] for row in forecast_rows] == [24, 48, 72],
          {"model_id": model_info["model_id"], "rows": forecast_rows}),
         ("forecast identifies the frozen TimesFM configuration", frozen_model,
          model_info),
         ("forecast availability does not authorize operational recommendation",
          operational["decision"] == "LOW_CONFIDENCE"
          and not operational["automatic_recommendation_authorized"], operational["decision"])])

    completed = _snapshot()
    completed["irrigation_history"] = [{
        "date": OPENING_DAY.isoformat(), "net_mm": 100.0,
        "source": "synthetic completion event",
        "available_at": (NOW - timedelta(hours=1)).isoformat(),
        "parcel_id": "synthetic-parcel", "status": "COMPLETED",
        "completion_event": "completion-1",
    }]
    actual_rec = recommendation_from_snapshot(completed)
    confirmed = _snapshot()
    confirmed["irrigation_history"] = [{
        **completed["irrigation_history"][0], "status": "CONFIRMED",
    }]
    planned_rec = recommendation_from_snapshot(confirmed)
    unavailable_history = _snapshot()
    unavailable_history["irrigation_history"] = [{
        **completed["irrigation_history"][0],
        "available_at": (NOW + timedelta(hours=1)).isoformat(),
    }]
    unavailable_rec = recommendation_from_snapshot(unavailable_history)
    rows["S09_ACTUALITY_GUARD"] = _entry(
        "S09_ACTUALITY_GUARD",
        {"completed_event_status": "COMPLETED", "unapplied_plan_status": "CONFIRMED"},
        {"completed_event_used": True, "confirmed_plan_decision": "INSUFFICIENT_DATA",
         "future_available_event_decision": "INSUFFICIENT_DATA"},
        {"completed_event_decision": actual_rec["decision"],
         "confirmed_plan_decision": planned_rec["decision"],
         "future_available_event_decision": unavailable_rec["decision"],
         "confirmed_plan_reasons": planned_rec["reason_codes"]},
        [("only completed event contributes to balance",
          actual_rec["decision"] == "NO_IRRIGATION", actual_rec["decision"]),
         ("confirmed but unapplied plan is rejected",
          planned_rec["decision"] == "INSUFFICIENT_DATA"
          and "irrigation_history_not_verified_as_actual" in planned_rec["reason_codes"],
          planned_rec["reason_codes"]),
         ("future-available event is not used",
          unavailable_rec["decision"] == "INSUFFICIENT_DATA",
          unavailable_rec["reason_codes"])],
    )
    return list(rows.values())


def main():
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=ROOT / "examples" / "a07_acceptance_scenarios.json")
    args = parser.parse_args()
    results = run_scenarios()
    payload = {
        "report_version": "a07.acceptance.v1",
        "generated_at_utc": "fixed synthetic cases; no live data",
        "synthetic": True,
        "operational_validation": False,
        "scenario_count": len([item for item in results if item["id"].startswith("S") and item["id"] != "S09_ACTUALITY_GUARD"]),
        "requested_scenarios_passed": sum(
            item["test_status"] == "PASS"
            for item in results
            if item["id"].startswith("S") and item["id"] != "S09_ACTUALITY_GUARD"
        ),
        "supplemental_control_count": len(results) - 15,
        "supplemental_controls_passed": sum(
            item["test_status"] == "PASS" for item in results
            if item["id"] == "S09_ACTUALITY_GUARD"
        ),
        "passed": sum(item["test_status"] == "PASS" for item in results),
        "failed": sum(item["test_status"] != "PASS" for item in results),
        "scenarios": results,
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(payload, ensure_ascii=False, allow_nan=False, indent=2) + "\n",
                           encoding="utf-8")
    print(json.dumps({"output": str(args.output), "scenario_count": payload["scenario_count"],
                      "checks": len(results), "passed": payload["passed"], "failed": payload["failed"]}))
    if payload["failed"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()

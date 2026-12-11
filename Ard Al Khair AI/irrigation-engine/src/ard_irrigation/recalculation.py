"""Pure comparison helpers for recalculation; confirmed plans are never mutated."""
from __future__ import annotations

from datetime import datetime
from hashlib import sha256
import json
import math
from typing import Mapping

from .timesfm_adapter import history_fingerprint

_RELEVANT_INPUTS = (
    "as_of_date", "decision_date", "moisture_source", "rootzone_moisture_m3_m3",
    "field_capacity_m3_m3", "wilting_point_m3_m3", "root_depth_m", "depletion_fraction",
    "kc", "crop", "growth_stage", "irrigation_efficiency", "area_m2",
    "flow_liters_per_minute", "weather", "irrigation_history", "irrigation_constraints",
)


def resolve_forecast_action(previous_forecast: Mapping | None, current_history: list[dict],
                            *, calculation_at: datetime) -> dict:
    """Reuse an identical valid forecast, recompute changed inputs, or abstain on stale inputs."""
    if not isinstance(calculation_at, datetime) or calculation_at.utcoffset() is None:
        raise ValueError("calculation_at must be timezone-aware")
    if not current_history:
        return {"action": "unavailable", "reason_code": "no_current_moisture_history"}
    fingerprint = history_fingerprint(current_history)
    if previous_forecast is None:
        return {"action": "recompute", "reason_code": "no_existing_forecast",
                "input_fingerprint": fingerprint}
    old_fingerprint = previous_forecast.get("input_fingerprint")
    if old_fingerprint != fingerprint:
        return {"action": "recompute", "reason_code": "moisture_input_identity_changed",
                "input_fingerprint": fingerprint}
    valid_until = previous_forecast.get("valid_until")
    if valid_until is None:
        valid_until = previous_forecast.get("forecast_valid_until")
    if not isinstance(valid_until, str):
        return {"action": "unavailable", "reason_code": "forecast_validity_missing",
                "input_fingerprint": fingerprint}
    try:
        expiry = datetime.fromisoformat(valid_until.replace("Z", "+00:00"))
    except ValueError as exc:
        raise ValueError("forecast validity must be an ISO 8601 timestamp") from exc
    if expiry.utcoffset() is None:
        raise ValueError("forecast validity must include a timezone")
    if calculation_at.astimezone(expiry.tzinfo) < expiry:
        return {"action": "reuse", "reason_code": "identical_inputs_and_forecast_still_valid",
                "input_fingerprint": fingerprint}
    return {"action": "unavailable", "reason_code": "forecast_expired_without_new_moisture",
            "input_fingerprint": fingerprint}


def recalculate_recommendation(
    previous_recommendation: Mapping,
    new_recommendation: Mapping,
    *,
    existing_plan: Mapping | None,
    calculation_at: datetime,
    significance_thresholds: Mapping,
    recalculation_id: str | None = None,
) -> dict:
    """Compare revisions under caller-supplied thresholds without changing the existing plan."""
    if not isinstance(calculation_at, datetime) or calculation_at.utcoffset() is None:
        raise ValueError("calculation_at must be timezone-aware")
    thresholds = dict(significance_thresholds)
    date_days = thresholds.get("date_change_days")
    volume_m3 = thresholds.get("volume_change_m3")
    dose_mm = thresholds.get("dose_change_mm")
    for name, value in (("date_change_days", date_days), ("volume_change_m3", volume_m3),
                        ("dose_change_mm", dose_mm)):
        if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value) or value <= 0:
            raise ValueError(f"{name} must be an explicit positive finite threshold")

    previous_date = (existing_plan or {}).get("recommended_date") or previous_recommendation.get("recommended_date")
    proposed_date = new_recommendation.get("recommended_date")
    previous_volume = (existing_plan or {}).get("water_volume_m3")
    if previous_volume is None:
        previous_volume = previous_recommendation.get("total_water_volume_m3")
    proposed_volume = new_recommendation.get("total_water_volume_m3")
    fields = {
        "decision": (previous_recommendation.get("decision"), new_recommendation.get("decision")),
        "recommended_date": (previous_date, proposed_date),
        "total_water_volume_m3": (previous_volume, proposed_volume),
        "net_dose_mm": (previous_recommendation.get("net_dose_mm"), new_recommendation.get("net_dose_mm")),
        "gross_dose_mm": (previous_recommendation.get("gross_dose_mm"), new_recommendation.get("gross_dose_mm")),
    }
    changed = [name for name, (old, new) in fields.items() if old != new]
    significant = fields["decision"][0] != fields["decision"][1]
    if previous_date != proposed_date:
        if previous_date is None or proposed_date is None:
            significant = True
        else:
            from datetime import date
            delta = abs((date.fromisoformat(proposed_date) - date.fromisoformat(previous_date)).days)
            significant = significant or delta >= date_days
    if previous_volume != proposed_volume:
        if previous_volume is None or proposed_volume is None:
            significant = True
        else:
            significant = significant or abs(float(proposed_volume) - float(previous_volume)) >= volume_m3
    for field in ("net_dose_mm", "gross_dose_mm"):
        previous_dose, proposed_dose = fields[field]
        if previous_dose != proposed_dose:
            if previous_dose is None or proposed_dose is None:
                significant = True
            else:
                significant = significant or abs(float(proposed_dose) - float(previous_dose)) >= dose_mm

    identity = [
        previous_recommendation.get("recommendation_id"),
        new_recommendation.get("recommendation_id"),
        (existing_plan or {}).get("plan_id") or (existing_plan or {}).get("id"),
        calculation_at.isoformat(),
    ]
    identifier = recalculation_id or sha256(json.dumps(
        identity, sort_keys=True, ensure_ascii=False, allow_nan=False,
    ).encode("utf-8")).hexdigest()
    revision_required = bool(existing_plan and significant)
    reason_codes = ["recommendation_changed"] if changed else ["no_significant_input_change"]
    if revision_required:
        reason_codes.append("existing_plan_requires_explicit_revision")
    return {
        "recalculation_id": identifier,
        "old_plan_id": (existing_plan or {}).get("plan_id") or (existing_plan or {}).get("id"),
        "old_recommendation_id": previous_recommendation.get("recommendation_id"),
        "new_recommendation": dict(new_recommendation),
        "previous_date": previous_date,
        "proposed_date": proposed_date,
        "previous_volume_m3": previous_volume,
        "proposed_volume_m3": proposed_volume,
        "significant_change": significant,
        "changed_fields": changed,
        "reason_codes": reason_codes,
        "explanation_fr": [
            "La planification confirmée existante reste inchangée jusqu’à une décision explicite."
            if existing_plan else "Aucune planification métier existante n’a été modifiée."
        ],
        "revision_required": revision_required,
        "human_confirmation_required": True,
        "significance_thresholds": thresholds,
    }


def recalculate_snapshot(
    previous_snapshot: Mapping,
    current_snapshot: Mapping,
    previous_recommendation: Mapping,
    *,
    existing_plan: Mapping | None,
    previous_forecast: Mapping | None,
    current_moisture_history: list[dict] | None,
    calculation_at: datetime,
    significance_thresholds: Mapping,
    adapter=None,
    mode: str = "simulation",
    data_quality: Mapping | None = None,
) -> dict:
    """Recompute an agronomic result only for changed inputs and gate TimesFM by input identity."""
    from .recommendation_engine import recommendation_from_snapshot

    changed_inputs = [
        key for key in _RELEVANT_INPUTS
        if previous_snapshot.get(key) != current_snapshot.get(key)
    ]
    forecast_action = (
        resolve_forecast_action(previous_forecast, current_moisture_history,
                                calculation_at=calculation_at)
        if current_moisture_history else
        {"action": "unavailable", "reason_code": "no_current_moisture_history"}
    )
    if forecast_action["action"] == "recompute" and "regional_moisture_history" not in changed_inputs:
        changed_inputs.append("regional_moisture_history")
    if not changed_inputs:
        comparison = recalculate_recommendation(
            previous_recommendation, previous_recommendation, existing_plan=existing_plan,
            calculation_at=calculation_at, significance_thresholds=significance_thresholds,
        )
        comparison.update(
            status="no_new_relevant_data",
            new_recommendation=dict(previous_recommendation),
            changed_input_fields=[],
            forecast_action=forecast_action,
        )
        return comparison

    forecast = None
    if forecast_action["action"] == "reuse":
        forecast = previous_forecast
    elif forecast_action["action"] == "recompute":
        if adapter is None:
            raise ValueError("A local TimesFM adapter is required for changed moisture inputs")
        forecast = adapter.forecast(current_moisture_history, calculation_at=calculation_at)
    new_recommendation = recommendation_from_snapshot(
        current_snapshot, mode=mode, forecast=forecast, data_quality=data_quality,
        existing_plan=existing_plan,
    )
    comparison = recalculate_recommendation(
        previous_recommendation, new_recommendation, existing_plan=existing_plan,
        calculation_at=calculation_at, significance_thresholds=significance_thresholds,
    )
    comparison.update(
        status="recalculated",
        new_recommendation=new_recommendation,
        changed_input_fields=changed_inputs,
        forecast_action=forecast_action,
    )
    return comparison

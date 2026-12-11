"""Pure scientific scheduling proposals; no database or scheduler is used here."""
from __future__ import annotations

from datetime import date, datetime, timezone
from hashlib import sha256
import json
import math
from typing import Mapping


def _timestamp(value, name):
    if not isinstance(value, str):
        raise ValueError(f"{name} must be an ISO 8601 timestamp")
    try:
        parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError as exc:
        raise ValueError(f"{name} must be an ISO 8601 timestamp") from exc
    if parsed.utcoffset() is None:
        raise ValueError(f"{name} must include a timezone")
    return parsed.astimezone(timezone.utc)


def propose_schedule(
    recommendation: Mapping,
    available_slots: list[Mapping],
    *,
    now: datetime,
    constraints: Mapping | None = None,
    desired_window: Mapping | None = None,
    valid_until: datetime | None = None,
    proposal_id: str | None = None,
) -> dict:
    """Choose only an explicitly supplied slot that satisfies stated constraints."""
    if not isinstance(now, datetime) or now.utcoffset() is None:
        raise ValueError("now must be timezone-aware")
    if not isinstance(available_slots, list):
        raise ValueError("available_slots must be a list")
    if valid_until is not None and (
        not isinstance(valid_until, datetime) or valid_until.utcoffset() is None
    ):
        raise ValueError("valid_until must be timezone-aware")
    rules = dict(constraints or {})
    date_text = recommendation.get("recommended_date")
    volume = recommendation.get("total_water_volume_m3")
    duration = recommendation.get("duration_minutes")
    method = recommendation.get("irrigation_method")
    net_dose = recommendation.get("net_dose_mm")
    gross_dose = recommendation.get("gross_dose_mm")
    base = {
        "proposal_id": proposal_id,
        "recommended_date": date_text,
        "agronomic_recommended_date": date_text,
        "possible_time_window": None,
        "water_volume_m3": volume,
        "net_dose_mm": net_dose,
        "gross_dose_mm": gross_dose,
        "duration_minutes": duration,
        "irrigation_method": method,
        "reason_codes": [],
        "explanation_fr": [],
        "constraints_satisfied": False,
        "assumptions": ["Un bilan journalier ne détermine pas une heure optimale d’irrigation."],
        "valid_until": None if valid_until is None else valid_until.astimezone(timezone.utc).isoformat().replace("+00:00", "Z"),
        "human_confirmation_required": True,
    }
    if recommendation.get("decision") not in ("IRRIGATE_NOW", "SCHEDULE_IRRIGATION"):
        base.update(reason_codes=["recommendation_not_schedulable"],
                    explanation_fr=["La recommandation ne propose pas une irrigation à planifier."])
        return base
    if not date_text or not isinstance(volume, (int, float)) or isinstance(volume, bool) or not math.isfinite(volume):
        base.update(reason_codes=["required_quantity_or_date_missing"],
                    explanation_fr=["Une date agronomique et un volume calculé sont requis."])
        return base
    if (volume <= 0 or duration is None or isinstance(duration, bool)
            or not isinstance(duration, (int, float)) or not math.isfinite(duration) or duration <= 0):
        base.update(reason_codes=["duration_or_positive_volume_unavailable"],
                    explanation_fr=["Un volume positif et une durée calculable sont requis pour sélectionner un créneau."])
        return base
    for value in (net_dose, gross_dose):
        if (value is None or isinstance(value, bool) or not isinstance(value, (int, float))
                or not math.isfinite(value) or value < 0):
            base.update(reason_codes=["dose_unavailable_or_invalid"],
                        explanation_fr=["Les doses nette et brute doivent être disponibles et non négatives."])
            return base
    if not method:
        base.update(reason_codes=["irrigation_method_missing"],
                    explanation_fr=["La méthode d’irrigation doit être fournie, elle n’est pas supposée."])
        return base
    try:
        recommended_day = date.fromisoformat(date_text)
    except (TypeError, ValueError) as exc:
        raise ValueError("recommended_date must be an ISO calendar date") from exc
    if recommended_day < now.astimezone(timezone.utc).date():
        base.update(reason_codes=["recommended_date_is_past"],
                    explanation_fr=["Une nouvelle proposition opérationnelle ne peut pas utiliser une date passée."])
        return base
    window_start = window_end = recommended_day
    if desired_window is not None:
        try:
            window_start = date.fromisoformat(desired_window["start_date"])
            window_end = date.fromisoformat(desired_window["end_date"])
        except (KeyError, TypeError, ValueError) as exc:
            raise ValueError("desired_window requires ISO start_date and end_date") from exc
        if window_start > window_end:
            raise ValueError("desired_window start_date must not follow end_date")
    if valid_until is not None and valid_until.astimezone(timezone.utc) <= now.astimezone(timezone.utc):
        base.update(reason_codes=["proposal_validity_expired"],
                    explanation_fr=["La validité fournie pour la proposition est déjà expirée."])
        return base
    if rules.get("allowed_methods") is not None and method not in rules["allowed_methods"]:
        base.update(reason_codes=["method_restricted"],
                    explanation_fr=["La méthode recommandée n’est pas autorisée par les contraintes fournies."])
        return base
    max_duration = rules.get("max_duration_minutes")
    if max_duration is not None and (
        isinstance(max_duration, bool) or not isinstance(max_duration, (int, float))
        or not math.isfinite(max_duration) or max_duration <= 0
    ):
        raise ValueError("max_duration_minutes must be a positive finite number")
    if max_duration is not None and duration > max_duration:
        base.update(reason_codes=["maximum_duration_exceeded"],
                    explanation_fr=["La durée calculée dépasse la durée maximale autorisée."])
        return base
    water_limit = rules.get("available_water_m3")
    if water_limit is not None and (
        isinstance(water_limit, bool) or not isinstance(water_limit, (int, float))
        or not math.isfinite(water_limit) or water_limit < 0
    ):
        raise ValueError("available_water_m3 must be a non-negative finite number")
    if water_limit is not None and volume > water_limit:
        base.update(reason_codes=["water_availability_exceeded"],
                    explanation_fr=["Le volume proposé dépasse la disponibilité d’eau déclarée."])
        return base

    eligible = []
    now_utc = now.astimezone(timezone.utc)
    for slot in available_slots:
        start = _timestamp(slot.get("start_at"), "slot.start_at")
        end = _timestamp(slot.get("end_at"), "slot.end_at")
        flow = slot.get("flow_rate_m3_h")
        if end <= start or start < now_utc or not window_start <= start.date() <= window_end:
            continue
        if slot.get("irrigation_method") not in (None, method):
            continue
        if isinstance(flow, bool) or not isinstance(flow, (int, float)) or not math.isfinite(flow) or flow <= 0:
            continue
        duration_capacity = (end - start).total_seconds() / 60
        volume_capacity = flow * duration / 60
        if (duration_capacity < duration
                or volume_capacity < volume and not math.isclose(
                    volume_capacity, volume, rel_tol=1e-12, abs_tol=1e-9
                )):
            continue
        eligible.append((abs((start.date() - recommended_day).days), start, end))
    if not eligible:
        base.update(
            reason_codes=["no_explicit_compatible_slot"],
            explanation_fr=["Aucun créneau explicitement fourni ne satisfait date, durée, débit et contraintes d’eau."],
        )
        return base
    _, start, end = min(eligible, key=lambda item: (item[0], item[1]))
    scheduled_day = start.date()
    date_reason = (
        "explicit_slot_matches_agronomic_date" if scheduled_day == recommended_day
        else "slot_advanced_within_supplied_window" if scheduled_day < recommended_day
        else "slot_postponed_within_supplied_window"
    )
    base.update(
        proposal_id=proposal_id or sha256(json.dumps(
            [recommendation, start.isoformat(), end.isoformat(), rules, desired_window,
             base["valid_until"]],
            sort_keys=True, ensure_ascii=False, allow_nan=False, default=str,
        ).encode("utf-8")).hexdigest(),
        possible_time_window={
            "start_at": start.isoformat().replace("+00:00", "Z"),
            "end_at": end.isoformat().replace("+00:00", "Z"),
        },
        recommended_date=scheduled_day.isoformat(),
        constraints_satisfied=True,
        reason_codes=[date_reason, "explicit_slot_satisfies_constraints"],
        explanation_fr=[
            f"Le créneau fourni couvre le volume de {volume:.3f} m³ et la durée de {duration:.1f} minutes."
        ],
    )
    return base

"""A07 decision envelope around the qualified local FAO-56 implementation."""
from __future__ import annotations

from datetime import date, datetime, timedelta
import math
from typing import Mapping

from .science import recommend_irrigation

MODEL_LIMITATIONS = (
    "Les intervalles Q10–Q90 de TimesFM sont informatifs et ne garantissent pas une couverture de 80 %.",
    "Les estimations SMAP régionales ne sont pas des mesures racinaires de la parcelle.",
    "Les humidifications rapides et certains événements extrêmes restent insuffisamment couverts.",
    "La validation opérationnelle n’est pas acquise; aucun équipement ne peut être activé automatiquement.",
)


def _validate_actual_irrigation_history(snapshot: Mapping) -> None:
    history = snapshot.get("irrigation_history")
    if not isinstance(history, list):
        raise ValueError("irrigation_history must be a list of completed application records")
    start = date.fromisoformat(snapshot["as_of_date"])
    decision_day = date.fromisoformat(snapshot.get("decision_date", start.isoformat()))
    calculation_at = snapshot.get("calculation_at")
    if history and calculation_at is None:
        raise ValueError("calculation_at is required to qualify completed irrigation history")
    if isinstance(calculation_at, str):
        try:
            calculation_at = datetime.fromisoformat(calculation_at.replace("Z", "+00:00"))
        except ValueError as exc:
            raise ValueError("calculation_at must be an ISO 8601 timestamp") from exc
    if calculation_at is not None and (
        not isinstance(calculation_at, datetime)
        or calculation_at.utcoffset() is None
        or calculation_at.utcoffset() != timedelta(0)
    ):
        raise ValueError("calculation_at must be timezone-aware UTC")
    for index, record in enumerate(history):
        if not isinstance(record, Mapping):
            raise ValueError(f"Irrigation record {index} must be an object")
        completion_event = record.get("completion_event")
        if (record.get("status") != "COMPLETED" or not isinstance(completion_event, str)
                or not completion_event.strip()):
            raise ValueError(
                f"Irrigation record {index} is not a recorded completed application"
            )
        try:
            applied_day = date.fromisoformat(record["date"])
            available_at = datetime.fromisoformat(record["available_at"].replace("Z", "+00:00"))
        except (KeyError, TypeError, ValueError, AttributeError) as exc:
            raise ValueError(
                f"Irrigation record {index} requires an ISO date and availability timestamp"
            ) from exc
        if available_at.utcoffset() is None:
            raise ValueError(f"Irrigation record {index} availability timestamp must include a timezone")
        if available_at.date() < applied_day:
            raise ValueError(f"Irrigation record {index} was available before its application date")
        if not isinstance(record.get("source"), str) or not record["source"].strip():
            raise ValueError(f"Irrigation record {index} requires a source")
        parcel_id = record.get("parcel_id")
        if not isinstance(parcel_id, str) or not parcel_id.strip():
            raise ValueError(f"Irrigation record {index} requires a parcel_id")
        if snapshot.get("parcel_id") is not None and parcel_id != snapshot["parcel_id"]:
            raise ValueError(f"Irrigation record {index} belongs to a different parcel")
        net_mm = record.get("net_mm")
        if (isinstance(net_mm, bool) or not isinstance(net_mm, (int, float))
                or not math.isfinite(net_mm) or net_mm < 0):
            raise ValueError(f"Irrigation record {index} net_mm must be finite and non-negative")
        if not start <= applied_day <= decision_day:
            raise ValueError(
                f"Irrigation record {index} date must be between the opening and decision dates"
            )
        if calculation_at is not None and available_at > calculation_at:
            raise ValueError(f"Irrigation record {index} was not available at calculation time")


def _iso_day(value) -> str | None:
    if isinstance(value, datetime):
        return value.date().isoformat()
    if isinstance(value, date):
        return value.isoformat()
    return value if isinstance(value, str) else None


def recommendation_from_snapshot(
    snapshot: Mapping,
    *,
    mode: str = "simulation",
    forecast: Mapping | None = None,
    data_quality: Mapping | None = None,
    existing_plan: Mapping | None = None,
    recommendation_id: str | None = None,
) -> dict:
    """Return a conditional scientific proposal; this function never authorizes actuation."""
    if mode not in ("historical", "simulation", "operational"):
        raise ValueError("mode must be historical, simulation or operational")
    quality = dict(data_quality or {})
    base = {
        "recommendation_id": recommendation_id,
        "decision": None,
        "priority": None,
        "recommended_date": None,
        "recommended_window": None,
        "net_dose_mm": None,
        "gross_dose_mm": None,
        "water_volume_m3_per_ha": None,
        "total_water_volume_m3": None,
        "duration_minutes": None,
        "irrigation_method": snapshot.get("irrigation_method"),
        "confidence_status": "UNASSESSED",
        "reason_codes": [],
        "explanation_fr": [],
        "warnings": list(MODEL_LIMITATIONS),
        "data_quality": quality,
        "assumptions": [],
        "model_version": forecast.get("model_id") if forecast else None,
        "automatic_recommendation_authorized": False,
        "human_confirmation_required": True,
        "revision_required": False,
        "calculation": None,
    }

    if snapshot.get("moisture_source") != "field_rootzone":
        base.update(
            decision="INSUFFICIENT_DATA",
            confidence_status="ABSTAINED",
            reason_codes=["parcel_rootzone_measurement_required"],
            explanation_fr=["Une mesure d’humidité de la zone racinaire de la parcelle est indispensable pour calculer une dose."],
        )
        base["warnings"].append("Une prévision SMAP régionale reste informative et ne remplace pas cette mesure.")
        return base

    if "irrigation_history" not in snapshot or snapshot.get("irrigation_history") is None:
        base.update(
            decision="INSUFFICIENT_DATA",
            confidence_status="ABSTAINED",
            reason_codes=["actual_irrigation_history_unavailable"],
            explanation_fr=["L’historique des irrigations réellement effectuées doit être fourni explicitement."],
        )
        return base
    try:
        _validate_actual_irrigation_history(snapshot)
    except (KeyError, TypeError, ValueError):
        base.update(
            decision="INSUFFICIENT_DATA",
            confidence_status="ABSTAINED",
            reason_codes=["irrigation_history_not_verified_as_actual"],
            explanation_fr=["Les apports doivent être des événements terminés, datés et traçables; un plan confirmé ne suffit pas."],
        )
        base["warnings"].append(
            "L’historique d’irrigation contient des événements qui ne peuvent pas être qualifiés comme des apports réalisés."
        )
        return base

    if mode == "operational" and (
        quality.get("status") != "qualified"
        or quality.get("field_rootzone_status") != "qualified"
        or quality.get("field_measurement_scope") != "parcel"
        or quality.get("weather_status") != "qualified"
        or quality.get("freshness_status") != "qualified"
    ):
        base.update(
            decision="LOW_CONFIDENCE",
            confidence_status="ABSTAINED",
            reason_codes=["operational_inputs_not_qualified"],
            explanation_fr=["Les mesures racinaires locales et la météo doivent être qualifiées avant toute proposition opérationnelle."],
        )
        return base

    result = recommend_irrigation(snapshot)
    calculation = dict(result.data)
    missing = calculation.get("missing_inputs", [])
    essential_missing = [name for name in missing if name not in ("area_m2", "flow_liters_per_minute")]
    if essential_missing:
        base.update(
            decision="INSUFFICIENT_DATA",
            confidence_status="ABSTAINED",
            reason_codes=["required_inputs_missing"],
            explanation_fr=["Des entrées agronomiques ou météorologiques indispensables sont indisponibles."],
            calculation=calculation,
        )
        base["warnings"].append("Certaines données agronomiques ou météorologiques requises sont indisponibles.")
        return base

    recommended = calculation.get("irrigation_recommended")
    recommended_date = calculation.get("recommended_date")
    if recommended is True:
        issue_day = _iso_day(snapshot.get("decision_date") or snapshot.get("as_of_date"))
        status = "IRRIGATE_NOW" if recommended_date == issue_day else "SCHEDULE_IRRIGATION"
        reasons = ["rootzone_depletion_reaches_raw"]
    elif recommended is False and existing_plan:
        status = "POSTPONE_IRRIGATION"
        reasons = ["updated_balance_does_not_reach_raw"]
        recommended_date = None
        base["revision_required"] = True
    elif recommended is False:
        status = "NO_IRRIGATION"
        reasons = ["projected_depletion_below_raw"]
        recommended_date = None
    else:
        status = "INSUFFICIENT_DATA"
        reasons = ["water_balance_incomplete"]
        recommended_date = None

    gross = calculation.get("recommended_water_mm") if recommended is True else None
    net = calculation.get("recommended_net_mm") if recommended is True else None
    total_liters = calculation.get("recommended_volume_liters") if recommended is True else None
    confidence = "QUALIFIED_INPUTS_INTERVALS_UNCALIBRATED" if (
        mode == "operational" and quality.get("status") == "qualified"
    ) else "CONDITIONAL_SCIENTIFIC_ESTIMATE"
    priority = {
        "IRRIGATE_NOW": "high",
        "SCHEDULE_IRRIGATION": "medium",
        "POSTPONE_IRRIGATION": "medium",
        "NO_IRRIGATION": "low",
    }.get(status)
    base.update(
        decision=status,
        priority=priority,
        recommended_date=recommended_date,
        net_dose_mm=net,
        gross_dose_mm=gross,
        water_volume_m3_per_ha=None if gross is None else gross * 10,
        total_water_volume_m3=None if total_liters is None else total_liters / 1000,
        duration_minutes=calculation.get("estimated_duration_minutes") if recommended is True else None,
        confidence_status=confidence,
        reason_codes=reasons,
        explanation_fr=list(calculation.get("explanation_fr", [])),
        calculation=calculation,
        assumptions=[
            "La dose provient du bilan FAO-56 existant et d’une mesure racinaire locale.",
            "La prévision TimesFM régionale n’est pas additionnée au bilan parcellaire.",
            "Les quantiles TimesFM ne sont pas interprétés comme une probabilité de réussite.",
        ],
    )
    if forecast is None:
        base["warnings"].append("Aucune prévision TimesFM n’est associée à ce calcul agronomique.")
    else:
        base["warnings"].extend(forecast.get("limits", ()))
    if base["duration_minutes"] is None and gross is not None:
        base["warnings"].append("Durée indisponible : une superficie et un débit qualifiés sont requis.")
    if missing:
        base["warnings"].append("Des paramètres nécessaires au calcul du volume ou de la durée sont indisponibles.")
    return base

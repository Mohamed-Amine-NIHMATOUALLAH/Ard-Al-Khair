"""Qualification and assembly boundary for operational sources feeding A07."""
from __future__ import annotations

from collections.abc import Mapping, Sequence
from datetime import date, datetime, timedelta, timezone
from math import isfinite
from typing import Any

from .a07_contracts import SCHEMA_VERSION, validate_request_context

MAX_OBSERVATION_AGE = timedelta(hours=168)
MAX_WEATHER_ISSUE_AGE = timedelta(hours=6)

_AGRONOMIC_FIELDS = (
    "crop_type", "growth_stage", "soil_type", "field_capacity_m3_m3",
    "permanent_wilting_point_m3_m3", "root_depth_m", "depletion_fraction",
    "crop_coefficient", "area_ha", "irrigation_method", "irrigation_efficiency",
    "flow_rate_m3_h", "irrigation_constraints",
)

_ABSTENTION_TEXT_FR = {
    "regional_history_unavailable": "Aucun historique SMAP régional qualifié n’est disponible.",
    "regional_history_contract_unverified": "La compatibilité de la série SMAP avec le protocole quotidien de développement n’est pas démontrée.",
    "regional_history_not_512": "L’historique régional doit contenir exactement 512 observations quotidiennes.",
    "regional_history_duplicate_dates": "L’historique régional contient des dates dupliquées.",
    "regional_history_not_consecutive": "L’historique régional contient des jours manquants ou n’est pas ordonné.",
    "regional_history_stale": "La dernière observation régionale dépasse la limite de fraîcheur de 168 heures.",
    "regional_history_invalid_observation": "Une observation régionale ne respecte pas les critères de provenance, d’unité ou de qualité.",
    "field_rootzone_measurement_required": "Aucune mesure locale qualifiée de l’humidité racinaire n’est disponible; SMAP ne la remplace pas.",
    "field_rootzone_measurement_invalid": "La mesure locale de l’humidité racinaire ne peut pas être qualifiée.",
    "weather_source_unavailable": "Aucune donnée Open-Meteo normalisée n’est disponible.",
    "weather_issue_at_missing": "L’heure fiable d’émission de la prévision météo est indisponible.",
    "weather_received_after_calculation": "La prévision météo a été reçue après l’instant du calcul.",
    "weather_issue_after_calculation": "La prévision météo a été émise après l’instant du calcul.",
    "weather_issue_stale": "L’émission de la prévision météo dépasse la limite de fraîcheur de six heures.",
    "weather_record_invalid": "Une donnée météo ne respecte pas les exigences de type, d’unité ou d’horodatage.",
    "agronomic_inputs_missing": "Des caractéristiques agronomiques ou contraintes d’irrigation sont indisponibles.",
    "agronomic_inputs_invalid": "Une caractéristique agronomique ou contrainte d’irrigation est invalide.",
    "irrigation_history_unavailable": "L’historique des apports réellement effectués n’est pas qualifié.",
    "irrigation_history_invalid": "L’historique d’irrigation contient un apport non confirmé comme réalisé.",
}


def _utc(value: Any, name: str) -> datetime:
    if isinstance(value, datetime):
        parsed = value
    elif isinstance(value, str):
        try:
            parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
        except ValueError as exc:
            raise ValueError(f"{name} must be an ISO 8601 timestamp") from exc
    else:
        raise ValueError(f"{name} must be an ISO 8601 timestamp")
    if parsed.utcoffset() is None or parsed.utcoffset() != timedelta(0):
        raise ValueError(f"{name} must use UTC")
    return parsed.astimezone(timezone.utc)


def _finite(value: Any, *, minimum: float | None = None, maximum: float | None = None) -> bool:
    if isinstance(value, bool) or not isinstance(value, (int, float)) or not isfinite(value):
        return False
    return (minimum is None or value >= minimum) and (maximum is None or value <= maximum)


def _history_contract_is_qualified(contract: Any) -> bool:
    if not isinstance(contract, Mapping) or contract.get("compatibility_status") != "verified":
        return False
    required = ("product_id", "product_version", "source", "cell_id", "daily_aggregation_method",
                "development_contract_id")
    if any(not isinstance(contract.get(key), str) or not contract[key].strip() for key in required):
        return False
    if contract["source"] != f"{contract['product_id']}.{contract['product_version']}":
        return False
    return (
        contract.get("temporal_resolution") == "daily"
        and _finite(contract.get("spatial_resolution_m"), minimum=0.000001)
        and _finite(contract.get("latitude"), minimum=-90, maximum=90)
        and _finite(contract.get("longitude"), minimum=-180, maximum=180)
    )


def _qualify_regional_history(history: Any, contract: Any, calculation_at: datetime) -> tuple[list[dict], list[str]]:
    reasons: list[str] = []
    if not isinstance(history, Sequence) or isinstance(history, (str, bytes)):
        return [], ["regional_history_unavailable"]
    if not history:
        return [], ["regional_history_unavailable"]
    contract_valid = _history_contract_is_qualified(contract)
    if not contract_valid:
        reasons.append("regional_history_contract_unverified")
    if len(history) != 512:
        reasons.append("regional_history_not_512")
    seen_dates: set[datetime] = set()
    parsed_dates: list[datetime] = []
    normalized: list[dict] = []
    invalid_row = False
    cell_id = contract.get("cell_id") if isinstance(contract, Mapping) else None
    source = contract.get("source") if isinstance(contract, Mapping) else None
    resolution = contract.get("spatial_resolution_m") if isinstance(contract, Mapping) else None
    latitude = contract.get("latitude") if isinstance(contract, Mapping) else None
    longitude = contract.get("longitude") if isinstance(contract, Mapping) else None
    for row in history:
        if not isinstance(row, Mapping):
            invalid_row = True
            continue
        try:
            observed = _utc(row.get("observation_date"), "observation_date")
            available = _utc(row.get("available_at"), "available_at")
        except ValueError:
            invalid_row = True
            continue
        if observed.time() != datetime.min.time():
            invalid_row = True
        if observed in seen_dates:
            if "regional_history_duplicate_dates" not in reasons:
                reasons.append("regional_history_duplicate_dates")
        seen_dates.add(observed)
        parsed_dates.append(observed)
        if available < observed or available > calculation_at:
            invalid_row = True
        if (row.get("unit") != "m3/m3" or row.get("measurement_scope") != "regional"
                or row.get("quality") != "qualified" or row.get("source") != source
                or row.get("cell_id") != cell_id
                or not _finite(row.get("latitude"), minimum=-90, maximum=90)
                or not _finite(row.get("longitude"), minimum=-180, maximum=180)
                or row.get("latitude") != latitude or row.get("longitude") != longitude
                or not _finite(row.get("spatial_resolution_m"), minimum=0.000001)
                or not _finite(row.get("soil_moisture_rootzone_m3_m3"), minimum=0, maximum=1)
                or not isinstance(row.get("provenance"), str) or not row["provenance"].strip()):
            invalid_row = True
        if row.get("spatial_resolution_m") != resolution:
            invalid_row = True
        granule_id = row.get("granule_id")
        granule_ids = row.get("granule_ids")
        if not (
            isinstance(granule_id, str) and granule_id.strip()
            or isinstance(granule_ids, list) and granule_ids
            and all(isinstance(item, str) and item.strip() for item in granule_ids)
        ):
            invalid_row = True
        normalized.append(dict(row))
    ordered_dates = sorted(parsed_dates)
    if parsed_dates != ordered_dates or any(
        following - previous != timedelta(days=1)
        for previous, following in zip(ordered_dates, ordered_dates[1:])
    ):
        reasons.append("regional_history_not_consecutive")
    if invalid_row:
        reasons.append("regional_history_invalid_observation")
    if len(parsed_dates) == 512 and parsed_dates:
        if calculation_at - max(parsed_dates) > MAX_OBSERVATION_AGE:
            reasons.append("regional_history_stale")
    if reasons:
        return [], list(dict.fromkeys(reasons))
    return normalized, []


def _qualify_local_measurement(measurement: Any, parcel_id: str, calculation_at: datetime) -> tuple[dict | None, str | None]:
    if measurement is None:
        return None, "field_rootzone_measurement_required"
    if not isinstance(measurement, Mapping):
        return None, "field_rootzone_measurement_invalid"
    try:
        observed = _utc(measurement.get("observation_date"), "observation_date")
        available = _utc(measurement.get("available_at"), "available_at")
    except ValueError:
        return None, "field_rootzone_measurement_invalid"
    valid = (
        measurement.get("measurement_scope") == "parcel"
        and measurement.get("parcel_id") == parcel_id
        and measurement.get("unit") == "m3/m3"
        and measurement.get("quality") == "qualified"
        and isinstance(measurement.get("source"), str)
        and bool(measurement["source"].strip())
        and isinstance(measurement.get("provenance"), str)
        and bool(measurement["provenance"].strip())
        and _finite(measurement.get("soil_moisture_rootzone_m3_m3"), minimum=0, maximum=1)
        and available >= observed
        and available <= calculation_at
        and calculation_at - observed <= MAX_OBSERVATION_AGE
    )
    return (dict(measurement), None) if valid else (None, "field_rootzone_measurement_invalid")


def qualify_local_measurement(
    measurement: Any, *, parcel_id: str, calculation_at: str | datetime
) -> tuple[dict | None, str | None]:
    """Expose the A08 local-measurement qualification for service-boundary reuse."""
    return _qualify_local_measurement(
        measurement, parcel_id, _utc(calculation_at, "calculation_at")
    )


def _weather_reasons(records: Any, calculation_at: datetime) -> list[str]:
    if not isinstance(records, Sequence) or isinstance(records, (str, bytes)) or not records:
        return ["weather_source_unavailable"]
    reasons: list[str] = []
    for record in records:
        if not isinstance(record, Mapping):
            reasons.append("weather_record_invalid")
            continue
        try:
            valid_at = _utc(record.get("valid_at"), "valid_at")
            received_at = _utc(record.get("received_at"), "received_at")
            issue_at = _utc(record["issue_at"], "issue_at") if record.get("issue_at") is not None else None
        except ValueError:
            reasons.append("weather_record_invalid")
            continue
        if (record.get("kind") != "forecast"
                or not isinstance(record.get("source"), str) or not record["source"].strip()
                or not isinstance(record.get("provenance"), str) or not record["provenance"].strip()
                or record.get("quality") != "fresh"):
            reasons.append("weather_record_invalid")
        if received_at > calculation_at:
            reasons.append("weather_received_after_calculation")
        if issue_at is None:
            reasons.append("weather_issue_at_missing")
        else:
            if issue_at > calculation_at:
                reasons.append("weather_issue_after_calculation")
            if issue_at > received_at or calculation_at - issue_at > MAX_WEATHER_ISSUE_AGE:
                reasons.append("weather_issue_stale")
        if valid_at < calculation_at - MAX_WEATHER_ISSUE_AGE:
            reasons.append("weather_record_invalid")
        for key, lower, upper in (
            ("temperature_c", -90, 65), ("relative_humidity_pct", 0, 100),
            ("wind_speed_m_s", 0, None), ("solar_radiation_mj_m2", 0, None),
            ("precipitation_mm", 0, None), ("reference_evapotranspiration_mm", 0, None),
        ):
            value = record.get(key)
            if value is None or not _finite(value, minimum=lower, maximum=upper):
                reasons.append("weather_record_invalid")
    return list(dict.fromkeys(reasons))


def map_open_meteo_to_a07(current: Any, forecast: Any, *, calculation_at: str | datetime) -> dict:
    """Keep modeled current conditions separate and map hourly forecasts without inventing issue times."""
    calculated = _utc(calculation_at, "calculation_at")
    current_data = current.data
    forecast_data = forecast.data
    timestamps = forecast.timestamps
    received_at = timestamps.get("received_at")
    issue_at = timestamps.get("issue_at")
    if received_at is None:
        raise ValueError("Open-Meteo receipt timestamp is unavailable")
    received = _utc(received_at, "received_at")
    if received > calculated:
        raise ValueError("Open-Meteo data was received after calculation_at")
    expected_units = {
        "temperature_2m": "°C",
        "relative_humidity_2m": "%",
        "wind_speed_10m": "m/s",
        "shortwave_radiation": "W/m²",
        "precipitation": "mm",
        "et0_fao_evapotranspiration": "mm",
    }
    for key, unit in expected_units.items():
        if forecast.units.get(f"hourly.{key}") != unit:
            raise ValueError(f"Unexpected Open-Meteo unit for hourly.{key}")
    modelled_current = {
        "kind": "model_estimate",
        "source": current.source,
        "valid_at": current_data["current"]["valid_at"],
        "received_at": received.isoformat(),
        "issue_at": issue_at,
        "calculation_at": calculated.isoformat(),
        "values": dict(current_data["current"]),
        "units": dict(current.units),
        "quality": dict(current.quality),
        "provenance": "Open-Meteo current values are model estimates, not parcel sensor observations.",
    }
    records = []
    for row in forecast_data.get("hourly", ()):
        valid = _utc(row.get("valid_at"), "valid_at")
        if valid < calculated:
            continue
        radiation = row.get("shortwave_radiation")
        records.append({
            "kind": "forecast",
            "issue_at": issue_at,
            "valid_at": row["valid_at"],
            "received_at": received.isoformat(),
            "source": forecast.source,
            "temperature_c": row.get("temperature_2m"),
            "relative_humidity_pct": row.get("relative_humidity_2m"),
            "wind_speed_m_s": row.get("wind_speed_10m"),
            "solar_radiation_mj_m2": None if radiation is None else radiation * 0.0036,
            "precipitation_mm": row.get("precipitation"),
            "reference_evapotranspiration_mm": row.get("et0_fao_evapotranspiration"),
            "quality": forecast.quality.get("freshness"),
            "provenance": (
                "Open-Meteo hourly model forecast; shortwave radiation converted from W/m2 "
                "to MJ/m2 over one hour; issue_at retained as received."
            ),
        })
    return {
        "current_conditions": modelled_current,
        "weather_records": records,
        "timestamps": {
            "issue_at": issue_at,
            "received_at": received.isoformat(),
            "calculation_at": calculated.isoformat(),
        },
        "model": forecast_data.get("model"),
    }


def assemble_a07_calculation_request(
    *,
    context: Mapping[str, Any],
    agronomy: Mapping[str, Any],
    regional_history: Sequence[Mapping[str, Any]] | None,
    regional_history_contract: Mapping[str, Any] | None,
    field_rootzone_measurement: Mapping[str, Any] | None,
    weather_records: Sequence[Mapping[str, Any]] | None,
    irrigation_history: Sequence[Mapping[str, Any]] | None,
    irrigation_history_verified: bool = False,
) -> dict:
    """Build an a07.v1 request and separate the local root-zone measurement from regional history."""
    if not isinstance(context, Mapping) or not isinstance(agronomy, Mapping):
        raise ValueError("A07 context and agronomy must be objects")
    request_context = dict(context)
    if not isinstance(request_context.get("parcel_id"), str) or not request_context["parcel_id"].strip():
        raise ValueError("A07 parcel_id is required to qualify a local root-zone measurement")
    calculation_at = _utc(request_context.get("calculation_at"), "calculation_at")
    regional, regional_reasons = _qualify_regional_history(
        regional_history, regional_history_contract, calculation_at
    )
    local_measurement, local_reason = _qualify_local_measurement(
        field_rootzone_measurement, request_context.get("parcel_id", ""), calculation_at
    )
    weather_input_is_sequence = isinstance(weather_records, Sequence) and not isinstance(
        weather_records, (str, bytes)
    )
    weather = [dict(row) for row in weather_records if isinstance(row, Mapping)] if weather_input_is_sequence else []
    weather_reasons = _weather_reasons(weather_records, calculation_at)
    missing_agronomy = [key for key in _AGRONOMIC_FIELDS if agronomy.get(key) is None]
    invalid_agronomy = []
    numeric_ranges = (
        ("field_capacity_m3_m3", 0, 1), ("permanent_wilting_point_m3_m3", 0, 1),
        ("root_depth_m", 0.000001, None), ("depletion_fraction", 0.000001, 1),
        ("crop_coefficient", 0, None), ("area_ha", 0.000001, None),
        ("irrigation_efficiency", 0.000001, 1), ("flow_rate_m3_h", 0.000001, None),
    )
    for key, lower, upper in numeric_ranges:
        if agronomy.get(key) is not None and not _finite(
            agronomy[key], minimum=lower, maximum=upper
        ):
            invalid_agronomy.append(key)
    field_capacity = agronomy.get("field_capacity_m3_m3")
    wilting_point = agronomy.get("permanent_wilting_point_m3_m3")
    if (_finite(field_capacity, minimum=0, maximum=1)
            and _finite(wilting_point, minimum=0, maximum=1)
            and field_capacity <= wilting_point):
        invalid_agronomy.extend(("field_capacity_m3_m3", "permanent_wilting_point_m3_m3"))
    for key in ("crop_type", "growth_stage", "soil_type", "irrigation_method"):
        if agronomy.get(key) is not None and (
            not isinstance(agronomy[key], str) or not agronomy[key].strip()
        ):
            invalid_agronomy.append(key)
    if (agronomy.get("irrigation_constraints") is not None
            and not isinstance(agronomy["irrigation_constraints"], Mapping)):
        invalid_agronomy.append("irrigation_constraints")
    irrigation_input_is_sequence = isinstance(irrigation_history, Sequence) and not isinstance(
        irrigation_history, (str, bytes)
    )
    irrigation = (
        [dict(row) for row in irrigation_history if isinstance(row, Mapping)]
        if irrigation_input_is_sequence else []
    )
    irrigation_reasons: list[str] = []
    if not irrigation_input_is_sequence or not isinstance(irrigation_history_verified, bool) or not irrigation_history_verified:
        irrigation_reasons.append("irrigation_history_unavailable")
    else:
        if any(not isinstance(row, Mapping) for row in irrigation_history):
            irrigation_reasons.append("irrigation_history_invalid")
        for row in irrigation:
            try:
                applied_day = date.fromisoformat(row.get("date"))
                available = _utc(row.get("available_at"), "available_at")
            except (TypeError, ValueError):
                irrigation_reasons.append("irrigation_history_invalid")
                continue
            if (row.get("status") != "COMPLETED" or not row.get("completion_event")
                    or not isinstance(row.get("completion_event"), str)
                    or not row["completion_event"].strip()
                    or not isinstance(row.get("source"), str) or not row["source"].strip()
                    or row.get("parcel_id") != request_context.get("parcel_id")
                    or available > calculation_at
                    or available.date() < applied_day
                    or not _finite(row.get("net_mm"), minimum=0)):
                irrigation_reasons.append("irrigation_history_invalid")
    reasons = list(dict.fromkeys(
        regional_reasons + ([local_reason] if local_reason else []) + weather_reasons
        + (["agronomic_inputs_missing"] if missing_agronomy else [])
        + (["agronomic_inputs_invalid"] if invalid_agronomy else []) + irrigation_reasons
    ))
    request = {
        "schema_version": SCHEMA_VERSION,
        "context": request_context,
        "agronomy": dict(agronomy),
        "soil_moisture": regional,
        "weather": weather,
        "irrigation_history": irrigation,
    }
    validate_request_context(request)
    return {
        "schema_version": "a08.data-assembly.v1",
        "calculation_request": request,
        "field_rootzone_measurement": local_measurement,
        "regional_history_quality": {
            "status": "qualified" if not regional_reasons else "blocked",
            "input_observations": (
                len(regional_history) if isinstance(regional_history, Sequence)
                and not isinstance(regional_history, (str, bytes)) else 0
            ),
            "qualified_observations": len(regional),
            "reason_codes": regional_reasons,
            "contract": dict(regional_history_contract or {}),
        },
        "weather_quality": {
            "status": "qualified" if not weather_reasons else "blocked",
            "input_records": len(weather),
            "reason_codes": weather_reasons,
        },
        "field_rootzone_status": "qualified" if local_measurement else "blocked",
        "irrigation_history_status": "qualified" if not irrigation_reasons else "blocked",
        "readiness": {
            "regional_forecast_ready": not regional_reasons,
            "operational_recommendation_ready": not reasons,
            "automatic_actuation_authorized": False,
            "human_confirmation_required": True,
            "abstention_reasons": reasons,
            "explanation_fr": [_ABSTENTION_TEXT_FR[code] for code in reasons],
            "missing_agronomic_fields": missing_agronomy,
            "calculation_at": calculation_at.isoformat(),
        },
    }

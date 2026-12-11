"""Versioned JSON boundary for the A07 scientific package."""
from __future__ import annotations

from dataclasses import asdict, is_dataclass
from datetime import date, datetime, timezone
from enum import Enum
import json
import math
from pathlib import Path
from typing import Any, Literal, NotRequired, TypedDict

import numpy as np

SCHEMA_VERSION = "a07.v1"
SECTIONS = (
    "metadata", "parcel_context", "current_conditions", "soil_moisture_history",
    "soil_moisture_forecast", "evapotranspiration_series", "precipitation_series",
    "water_needs_series", "irrigation_threshold", "recommendation", "planning_proposal",
    "recalculation", "scenario_comparison", "model_information", "data_quality",
    "warnings", "limitations",
)


class A07RequestContext(TypedDict):
    request_id: str
    farm_id: str
    parcel_id: str
    crop_id: str
    latitude: float
    longitude: float
    timezone: str
    calculation_at: str
    analysis_period_start: str
    analysis_period_end: str
    mode: Literal["historical", "simulation", "operational"]


class A07AgronomicInput(TypedDict, total=False):
    crop_type: str | None
    growth_stage: str | None
    planting_date: str | None
    soil_type: str | None
    field_capacity_m3_m3: float | None
    permanent_wilting_point_m3_m3: float | None
    root_depth_m: float | None
    depletion_fraction: float | None
    crop_coefficient: float | None
    stress_coefficient: float | None
    area_ha: float | None
    irrigation_method: str | None
    irrigation_efficiency: float | None
    flow_rate_m3_h: float | None
    irrigation_constraints: dict[str, Any] | None
    values_provenance: dict[str, dict[str, Any]]


class A07SoilMoistureObservation(TypedDict):
    observation_date: str
    available_at: str
    soil_moisture_rootzone_m3_m3: float | None
    unit: Literal["m3/m3"]
    soil_moisture_surface_m3_m3: NotRequired[float | None]
    source: str
    quality: str | None
    spatial_resolution_m: float | None
    cell_id: NotRequired[str | None]
    granule_id: NotRequired[str | None]
    latitude: float | None
    longitude: float | None
    measurement_scope: Literal["regional", "parcel"]
    provenance: str | None


class A07WeatherRecord(TypedDict):
    kind: Literal["observation", "forecast", "reanalysis"]
    issue_at: str | None
    valid_at: str
    received_at: str
    source: str
    temperature_c: float | None
    relative_humidity_pct: float | None
    wind_speed_m_s: float | None
    solar_radiation_mj_m2: float | None
    precipitation_mm: float | None
    reference_evapotranspiration_mm: float | None
    quality: str | None
    provenance: str | None


class A07IrrigationRecord(TypedDict):
    date: str
    net_mm: float
    source: str
    available_at: str
    parcel_id: str
    status: Literal["COMPLETED"]
    completion_event: str


class A07CalculationRequest(TypedDict):
    schema_version: str
    context: A07RequestContext
    agronomy: A07AgronomicInput
    soil_moisture: list[A07SoilMoistureObservation]
    weather: list[A07WeatherRecord]
    irrigation_history: list[A07IrrigationRecord]


def validate_request_context(request: A07CalculationRequest) -> None:
    """Validate the shared identity/time envelope without filling optional science inputs."""
    if not isinstance(request, dict) or request.get("schema_version") != SCHEMA_VERSION:
        raise ValueError(f"schema_version must be {SCHEMA_VERSION}")
    context = request.get("context")
    if not isinstance(context, dict):
        raise ValueError("A07 request context is required")
    required = (
        "request_id", "farm_id", "parcel_id", "crop_id", "latitude", "longitude",
        "timezone", "calculation_at", "analysis_period_start", "analysis_period_end", "mode",
    )
    missing = [key for key in required if context.get(key) is None]
    if missing:
        raise ValueError("A07 request context is missing: " + ", ".join(missing))
    for key in ("request_id", "farm_id", "parcel_id", "crop_id", "timezone"):
        if not isinstance(context[key], str) or not context[key].strip():
            raise ValueError(f"{key} must be a non-empty string")
    if context["mode"] not in ("historical", "simulation", "operational"):
        raise ValueError("Invalid A07 calculation mode")
    for key, lower, upper in (("latitude", -90, 90), ("longitude", -180, 180)):
        value = context[key]
        if isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value):
            raise ValueError(f"{key} must be a finite coordinate")
        if not lower <= value <= upper:
            raise ValueError(f"{key} is outside its physical range")
    calculation_at = context["calculation_at"]
    if not isinstance(calculation_at, str):
        raise ValueError("calculation_at must be a UTC ISO 8601 timestamp")
    try:
        issued = datetime.fromisoformat(calculation_at.replace("Z", "+00:00"))
        start = date.fromisoformat(context["analysis_period_start"])
        end = date.fromisoformat(context["analysis_period_end"])
    except ValueError as exc:
        raise ValueError("A07 request dates must use ISO 8601") from exc
    if issued.utcoffset() != timezone.utc.utcoffset(issued):
        raise ValueError("calculation_at must use UTC")
    if start > end:
        raise ValueError("analysis period start must not follow its end")
    if not isinstance(request.get("agronomy"), dict):
        raise ValueError("A07 agronomic input object is required; unavailable values remain null")
    if not all(isinstance(request.get(key), list) for key in ("soil_moisture", "weather", "irrigation_history")):
        raise ValueError("soil_moisture, weather and irrigation_history must be lists")


def json_safe(value: Any) -> Any:
    if is_dataclass(value) and not isinstance(value, type):
        return json_safe(asdict(value))
    if isinstance(value, datetime):
        if value.utcoffset() is None:
            raise ValueError("Naive datetimes cannot be serialized")
        return value.astimezone(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")
    if isinstance(value, date):
        return value.isoformat()
    if isinstance(value, np.ndarray):
        return json_safe(value.tolist())
    if isinstance(value, np.generic):
        return json_safe(value.item())
    if isinstance(value, Enum):
        return json_safe(value.value)
    if isinstance(value, Path):
        return str(value)
    if isinstance(value, dict):
        return {str(key): json_safe(item) for key, item in value.items()}
    if isinstance(value, (list, tuple)):
        return [json_safe(item) for item in value]
    if isinstance(value, float) and not math.isfinite(value):
        raise ValueError("NaN and Infinity are not valid A07 JSON values")
    if value is None or isinstance(value, (str, int, float, bool)):
        return value
    raise TypeError(f"Unsupported JSON value: {type(value).__name__}")


def dashboard_contract(*, metadata: dict | None = None, **sections: Any) -> dict:
    unknown = set(sections) - set(SECTIONS)
    if unknown:
        raise ValueError(f"Unknown A07 output sections: {', '.join(sorted(unknown))}")
    result = {"schema_version": SCHEMA_VERSION}
    for section in SECTIONS:
        default = [] if section in ("soil_moisture_history", "soil_moisture_forecast",
                                   "evapotranspiration_series", "precipitation_series",
                                   "water_needs_series", "warnings", "limitations") else None
        result[section] = sections.get(section, default)
    result["metadata"] = metadata or {}
    return json_safe(result)


def to_json(value: Any) -> str:
    return json.dumps(json_safe(value), ensure_ascii=False, allow_nan=False, separators=(",", ":"))

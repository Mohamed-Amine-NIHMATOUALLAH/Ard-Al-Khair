from dataclasses import asdict, dataclass, field
import json
from typing import Any, ClassVar, Generic, TypedDict, TypeVar


class WeatherPoint(TypedDict):
    id: str
    latitude: float
    longitude: float
    timezone: str


class CurrentData(TypedDict):
    point: WeatherPoint
    provider_grid: dict[str, float]
    timezone: str
    model: str | None
    current: dict[str, float | int | str | None]


class ForecastData(TypedDict):
    point: WeatherPoint
    provider_grid: dict[str, float]
    timezone: str
    model: str | None
    hourly: list[dict[str, float | int | str | None]]
    daily: list[dict[str, float | int | str | None]]


class HistoryData(TypedDict):
    grid_id: int | None
    distance_km: float | None
    records: list[dict[str, Any]]
    statistics: dict[str, dict[str, float | int | None]]
    elevation_m: float | None
    available_file_years: list[int]
    point_id: str | None


class SoilData(TypedDict, total=False):
    status: str
    predictions: dict[int, dict[str, float | str]] | None
    feature_availability: dict[str, dict[str, str | bool]]


class RecommendationData(TypedDict, total=False):
    irrigation_recommended: bool | None
    recommended_date: str | None
    recommended_net_mm: float | None
    recommended_water_mm: float | None
    recommended_volume_liters: float | None
    estimated_duration_minutes: float | None
    water_stress_status: str
    missing_inputs: list[str]
    water_needs: list[dict[str, Any]]
    reserve_useful_mm: float
    readily_available_mm: float
    opening_deficit_mm: float
    explanation: list[str]
    explanation_fr: list[str]
    confidence_or_uncertainty: str
    model_version: str
    crop: str | None
    growth_stage: str | None


class ScheduleData(TypedDict, total=False):
    id: str
    parcel: str
    date: str
    status: str
    method: str
    source: str
    synthetic: bool
    revision: int
    recommended_mm: float | None
    applied_mm: float
    duration_min: float
    scheduled_date: str | None
    completion_event: str
    actual_fingerprint: str
    replaces: str | None
    replaces_revision: int | None


class IrrigationHistoryData(TypedDict):
    parcel: str
    operations: list[dict[str, Any]]


class AlertData(TypedDict):
    type: str
    severity: str
    point_id: str
    start: str
    end_inclusive: str
    value: float
    threshold: float
    explanation: str
    recommendation: str
    uncertainty: str


class EventData(TypedDict, total=False):
    id: str
    parcel: str
    trigger: str
    event_id: str
    at: str
    status: str
    fingerprint: str
    proposal: ScheduleData | None
    recommendation: dict[str, Any]
    synthetic: bool
    review_existing_id: str


Payload = TypeVar("Payload")


@dataclass(frozen=True, kw_only=True)
class Response(Generic[Payload]):
    data: Payload
    source: str
    timestamps: dict[str, str | None] = field(default_factory=dict)
    units: dict[str, str] = field(default_factory=dict)
    quality: dict[str, Any] = field(default_factory=dict)
    limits: tuple[str, ...] = ()
    errors: tuple[str, ...] = ()
    version: str = "2.0"
    kind: ClassVar[str] = "response"

    def to_dict(self):
        return {"kind": self.kind, **asdict(self), "limits": list(self.limits), "errors": list(self.errors)}

    def to_json(self):
        return json.dumps(self.to_dict(), ensure_ascii=False, allow_nan=False)


class WeatherCurrent(Response[CurrentData]):
    kind = "weather_current"


class WeatherForecast(Response[ForecastData]):
    kind = "weather_forecast"


class WeatherHistory(Response[HistoryData]):
    kind = "weather_history"


class SoilMoistureForecast(Response[SoilData]):
    kind = "soil_moisture_forecast"


class IrrigationRecommendation(Response[RecommendationData]):
    kind = "irrigation_recommendation"


class IrrigationSchedule(Response[ScheduleData]):
    kind = "irrigation_schedule"


class IrrigationHistory(Response[IrrigationHistoryData]):
    kind = "irrigation_history"


class ClimateAlert(Response[AlertData]):
    kind = "climate_alert"


class RecalculationEvent(Response[EventData]):
    kind = "recalculation_event"

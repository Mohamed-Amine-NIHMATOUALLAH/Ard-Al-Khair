from dataclasses import dataclass
from datetime import date
from math import isfinite

from .contracts import ClimateAlert


@dataclass(frozen=True)
class AlertThresholds:
    heavy_rain_mm: float = 20
    heat_c: float = 38
    frost_c: float = 0
    wind_gust_ms: float = 18
    dry_days: int = 5
    dry_max_total_mm: float = 2

    def __post_init__(self):
        values = (self.heavy_rain_mm, self.heat_c, self.frost_c, self.wind_gust_ms, self.dry_max_total_mm)
        if (not all(isfinite(v) for v in values) or self.heavy_rain_mm <= 0 or self.wind_gust_ms <= 0
                or self.dry_max_total_mm < 0 or self.heat_c <= self.frost_c
                or type(self.dry_days) is not int or not 2 <= self.dry_days <= 7):
            raise ValueError("Invalid climate thresholds")


def climate_alerts(forecast, thresholds=AlertThresholds(), irrigation=None, *, replay=False):
    if not replay and (forecast.quality.get("freshness") != "fresh" or forecast.quality.get("synthetic")):
        raise ValueError("Weather data are stale or synthetic")
    rows = forecast.data["daily"]
    point = forecast.data["point"]["id"]
    alerts = []
    rules = (
        ("heavy_rain", "precipitation_sum", thresholds.heavy_rain_mm, "mm/day", False, "Check drainage and review irrigation."),
        ("heat", "temperature_2m_max", thresholds.heat_c, "°C", False, "Check crop heat sensitivity and field moisture."),
        ("frost", "temperature_2m_min", thresholds.frost_c, "°C", True, "Check local frost protection."),
        ("strong_wind", "wind_gusts_10m_max", thresholds.wind_gust_ms, "m/s", False, "Check wind-sensitive operations."),
    )

    def emit(kind, begin, end, value, trigger, unit, advice, source, severity):
        alerts.append(ClimateAlert(data={"type":kind,"severity":severity,"point_id":point,"start":begin,
                                        "end_inclusive":end,"value":value,"threshold":trigger,
                                        "explanation":f"{kind}: indicative threshold met",
                                        "recommendation":advice,"uncertainty":"uncalibrated rule and source data"},
                                   source=source, timestamps=forecast.timestamps, units={"value":unit,"threshold":unit},
                                   quality=forecast.quality, limits=("Indicative agricultural alert.",)))

    for row in rows:
        day = row["valid_at"][:10]
        for kind, key, threshold, unit, below, advice in rules:
            value = row[key]
            if value is not None and (value <= threshold if below else value >= threshold):
                emit(kind, day, day, value, threshold, unit, advice, forecast.source,
                     "high" if kind in {"heavy_rain", "frost"} else "moderate")
    span = thresholds.dry_days
    for first in range(len(rows) - span + 1):
        window = rows[first:first+span]
        rain = [row["precipitation_sum"] for row in window]
        if None not in rain and sum(rain) <= thresholds.dry_max_total_mm:
            emit("forecast_dry_spell", window[0]["valid_at"][:10], window[-1]["valid_at"][:10], sum(rain),
                 thresholds.dry_max_total_mm, "mm/window", "Inspect field moisture before changing irrigation.",
                 forecast.source, "moderate")
            break
    if irrigation and irrigation.data.get("recommended_date"):
        on = irrigation.data["recommended_date"]
        date.fromisoformat(on)
        needs = next((row for row in irrigation.data["water_needs"] if row["date"] == on), {})
        deficit, raw = needs.get("projected_deficit_mm"), irrigation.data.get("readily_available_mm")
        if deficit is not None and raw is not None and deficit >= raw:
            emit("water_stress_risk", on, on, deficit, raw, "mm", "Verify root-zone moisture and the proposed dose.",
                 irrigation.source, "moderate")
    return alerts


def precipitation_deficit(history, *, point_id, as_of, days, reference_total_mm, trigger_fraction):
    """Return a threshold alert or an explicit no-alert/insufficient-input status.

    The reference total must be a local climatology for the same period and duration.
    """
    from datetime import timedelta

    if (type(days) is not int or days < 30 or not point_id or isinstance(as_of, str)
            or not isfinite(reference_total_mm) or reference_total_mm <= 0 or not 0 < trigger_fraction < 1):
        raise ValueError("Need a climatological reference, fraction and window of at least 30 days")
    if history.data.get("point_id") not in (None, point_id):
        raise ValueError("Point mismatch for precipitation deficit")
    begin = as_of - timedelta(days=days - 1)
    values = {row["date"]:row["precipitation_mm"] for row in history.data["records"]}
    rain = [values.get((begin + timedelta(days=offset)).isoformat()) for offset in range(days)]
    if any(value is None or not isfinite(value) or value < 0 for value in rain):
        return "insufficient_daily_coverage", None
    total, threshold = sum(rain), reference_total_mm * trigger_fraction
    if total > threshold:
        return "no_alert", None
    return "indicative_alert", ClimateAlert(
        data={"type":"meteorological_precipitation_deficit","severity":"moderate","point_id":point_id,
              "start":begin.isoformat(),"end_inclusive":as_of.isoformat(),"value":total,"threshold":threshold,
              "explanation":f"Total below configured fraction of the {reference_total_mm:g} mm climatological reference",
              "recommendation":"Check the local climatology and field moisture.",
              "uncertainty":"Uncalibrated threshold, dependent on the supplied climatology"},
        source=history.source,timestamps={"window_end":as_of.isoformat()},
        units={"value":"mm/window","threshold":"mm/window"},quality={"coverage_days":days},
        limits=("Not a validated drought index such as SPI.",))

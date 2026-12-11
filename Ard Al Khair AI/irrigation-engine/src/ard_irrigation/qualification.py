"""Scientific qualification and FAO-56 stress scenarios, separate from decisions."""
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from math import isfinite

from .water_balance import daily_balance, depth

STAGES = ("initial", "development", "mid_season", "late_season")
SOURCE_TYPES = frozenset(("local_measurement", "user_input", "agronomic_reference",
                          "spatial_estimate", "calculated_estimate", "explicit_assumption", "unavailable"))
UNITS = {"fc": "m3/m3", "wp": "m3/m3", "theta": "m3/m3", "zr": "m",
         "p": "fraction", "kc": "1", "efficiency": "fraction"}


def stress_coefficient(taw, p, deficit):
    """FAO-56 Eq. 84. The continuous branch requires 0 < p < 1."""
    depth(taw, "TAW")
    depth(p, "p")
    depth(deficit, "deficit")
    if taw <= 0 or not 0 < p < 1 or deficit > taw:
        raise ValueError("Stress requires TAW > 0, 0 < p < 1 and 0 <= Dr <= TAW")
    raw = taw * p
    if raw >= taw:
        raise ValueError("Stress denominator is numerically zero")
    if deficit <= raw:
        return 1.0
    return (taw - deficit) / (taw - raw)


def simple_kc(stage, initial, mid, end, progress=None):
    """Stage Kc with local stage progress, no implicit stage duration."""
    for name, value in (("initial", initial), ("mid", mid), ("end", end)):
        depth(value, name)
    if stage == "initial":
        return initial
    if stage == "mid_season":
        return mid
    if stage not in ("development", "late_season"):
        raise ValueError("Unknown crop stage")
    if depth(progress, "stage progress") > 1:
        raise ValueError("Invalid stage progress")
    start, finish = (initial, mid) if stage == "development" else (mid, end)
    return start + progress * (finish - start)


def stress_day(taw, opening, p, rain, irrigation, capillary, standard_et):
    """Apply single-Kc approximation once, using pre-ET deficit after wetting."""
    stress_coefficient(taw, p, opening)
    for name, value in (("rain", rain), ("irrigation", irrigation),
                        ("capillary", capillary), ("standard_et", standard_et)):
        depth(value, name)
    before_et = max(0, opening - rain - irrigation - capillary)
    ks = stress_coefficient(taw, p, before_et)
    adjusted = ks * standard_et
    result = daily_balance(taw, opening, rain, irrigation, capillary, adjusted)
    result.update(ks=ks, raw=taw*p, pre_et_deficit=before_et,
                  standard_et=standard_et, adjusted_et=adjusted,
                  stress_reduction=standard_et-adjusted,
                  unsatisfied_adjusted_et=adjusted-result["actual_et"],
                  unmet_et=standard_et-result["actual_et"])
    return result


@dataclass(frozen=True)
class Parameter:
    name: str
    value: float | None
    unit: str
    source: str
    source_type: str
    version: str
    timestamp: datetime | None = None
    received_at: datetime | None = None
    valid_domain: str = ""
    uncertainty: tuple[float, float] | None = None
    assumptions: tuple[str, ...] = ()
    qualification: str = "declared"
    method: str = ""
    depth_range_m: tuple[float, float] | None = None
    spatial_support: str = ""
    parcel_id: str = ""


def _aware(stamp):
    return isinstance(stamp, datetime) and stamp.utcoffset() is not None


def assess_a07_freshness(*, calculation_at, weather_issued_at, weather_received_at,
                         smap_observation_at=None, smap_available_at=None):
    """Apply the studied 6 h weather and 168 h SMAP age limits without conflating timestamps."""
    def parse(value, name):
        if isinstance(value, str):
            try:
                value = datetime.fromisoformat(value.replace("Z", "+00:00"))
            except ValueError as exc:
                raise ValueError(f"{name} must be an ISO 8601 timestamp") from exc
        if not _aware(value) or value.utcoffset() != timedelta(0):
            raise ValueError(f"{name} must be a timezone-aware UTC timestamp")
        return value.astimezone(timezone.utc)

    calculated = parse(calculation_at, "calculation_at")
    issued = parse(weather_issued_at, "weather_issued_at")
    received = parse(weather_received_at, "weather_received_at")
    missing, stale, invalid = [], [], []
    if issued > received or received > calculated or issued > calculated:
        invalid.append("weather_timestamp_order")
    else:
        if calculated - issued > timedelta(hours=6):
            stale.append("weather_issue_age_exceeds_6h")
        if calculated - received > timedelta(hours=6):
            stale.append("weather_receipt_age_exceeds_6h")

    observation = available = None
    if (smap_observation_at is None) != (smap_available_at is None):
        missing.append("smap_observation_or_availability_timestamp")
    elif smap_observation_at is not None:
        observation = parse(smap_observation_at, "smap_observation_at")
        available = parse(smap_available_at, "smap_available_at")
        if observation > available or available > calculated:
            invalid.append("smap_timestamp_order")
        elif calculated - observation > timedelta(hours=168):
            stale.append("smap_observation_age_exceeds_168h")

    return {
        "status": "qualified" if not (missing or stale or invalid) else
                  "insufficient_data" if missing else "stale" if stale else "invalid",
        "calculation_at": calculated.isoformat().replace("+00:00", "Z"),
        "weather_issue_age_hours": (calculated-issued).total_seconds()/3600,
        "weather_receipt_age_hours": (calculated-received).total_seconds()/3600,
        "smap_observation_age_hours": (
            (calculated-observation).total_seconds()/3600 if observation is not None else None
        ),
        "smap_receipt_delay_hours": (
            (available-observation).total_seconds()/3600 if available is not None else None
        ),
        "missing": missing,
        "stale": stale,
        "invalid": invalid,
    }


def assess_parameters(parameters, *, crop, stage, parcel_id, at, max_age, forecast_valid_until,
                      forecast_received_at, first_flux_at, scenario_margins=(), known_crops=()):
    """Return evidence checks for a human review, without producing a dose."""
    if not _aware(at) or not isinstance(max_age, timedelta) or max_age <= timedelta(0):
        raise ValueError("An aware issue timestamp and positive freshness limit are required")
    missing, unreliable, invalid = [], [], []
    if crop not in known_crops:
        missing.append("crop" if not crop else "unknown_crop")
    if stage not in STAGES:
        missing.append("stage" if not stage else "unknown_stage")
    if not parcel_id:
        missing.append("parcel_id")
    for name, unit in UNITS.items():
        item = parameters.get(name)
        if item is None or item.value is None or item.source_type == "unavailable":
            missing.append(name)
            continue
        upper = 1 if name in ("fc", "wp", "theta", "p", "efficiency") else float("inf")
        try:
            value = depth(item.value, name)
            if (item.name != name or item.unit != unit or value > upper
                    or (name in ("zr", "p", "efficiency") and value == 0)
                    or (name == "p" and value == 1) or item.source_type not in SOURCE_TYPES):
                raise ValueError(name)
            if item.uncertainty is not None:
                low, high = item.uncertainty
                if not depth(low, name) <= value <= depth(high, name) <= upper:
                    raise ValueError(name)
        except (TypeError, ValueError):
            invalid.append(name)
            continue
        if (not item.source or not item.version or not item.valid_domain or item.qualification != "reviewed"
                or not _aware(item.timestamp) or not _aware(item.received_at)
                or not item.timestamp <= item.received_at <= at):
            unreliable.append(name)
        if item.source_type in ("spatial_estimate", "explicit_assumption") and name in ("fc", "wp", "zr"):
            unreliable.append(name + "_local_support")
    fc, wp, zr = (parameters.get(key) for key in ("fc", "wp", "zr"))
    if not any(key in missing + invalid for key in ("fc", "wp")) and fc.value <= wp.value:
        invalid.append("fc_le_wp")
    local = parameters.get("theta")
    if local is not None and local.value is not None and "theta" not in invalid:
        if (local.source_type != "local_measurement" or local.parcel_id != parcel_id
                or local.method not in ("calibrated_sensor", "gravimetric_to_volumetric")
                or not local.spatial_support or not _aware(local.timestamp)
                or not timedelta(0) <= at-local.timestamp <= max_age):
            unreliable.append("local_moisture")
        if zr is not None and zr.value is not None and "zr" not in invalid:
            if (local.depth_range_m is None or len(local.depth_range_m) != 2
                    or local.depth_range_m[0] != 0 or local.depth_range_m[1] != zr.value):
                unreliable.append("rootzone_depth_support")
        if not _aware(first_flux_at) or not _aware(local.timestamp) or first_flux_at < max(local.timestamp, at):
            unreliable.append("flux_precedes_issue_or_overlaps_initial_state")
    if not _aware(forecast_valid_until) or not _aware(forecast_received_at):
        missing.append("forecast_timing")
    elif (forecast_received_at > at or forecast_valid_until <= at
          or at - forecast_received_at > max_age
          or (_aware(first_flux_at) and forecast_valid_until <= first_flux_at)):
        unreliable.append("forecast_timing")
    if not scenario_margins:
        missing.append("scenario_bounds")
    elif any(not isinstance(x, (int, float)) or isinstance(x, bool) or not isfinite(x) for x in scenario_margins):
        invalid.append("scenario_margins")
    elif min(scenario_margins) < 0 <= max(scenario_margins):
        unreliable.append("scenarios_cross_raw")
    return {"missing":missing, "invalid":invalid, "unreliable":unreliable,
            "abstain":bool(missing or invalid or unreliable), "requires_human_confirmation":True}


def sensitivity_case(*, fc, wp, zr, p, theta, kc, et0, rain, efficiency, area):
    """One bounded synthetic scenario. Dose fields describe a hypothetical refill."""
    for name, value in locals().copy().items():
        depth(value, name)
    if not 0 < efficiency <= 1 or area <= 0:
        raise ValueError("Invalid application efficiency or area")
    taw, opening = rootzone_state(fc, wp, zr, theta)
    result = stress_day(taw, opening, p, rain, 0, 0, kc*et0)
    net = result["final_deficit"]
    gross = net / efficiency
    return {**result, "hypothetical_net_mm":net, "hypothetical_gross_mm":gross,
            "hypothetical_volume_m3":gross*area/1000, "margin_to_raw_mm":net-result["raw"]}


def rootzone_state(fc, wp, zr, theta):
    """Return TAW and bounded initial depletion in mm for a homogeneous profile."""
    for name, value in (("fc", fc), ("wp", wp), ("zr", zr), ("theta", theta)):
        depth(value, name)
    if not wp < fc <= 1 or theta > 1 or zr <= 0:
        raise ValueError("Invalid soil profile")
    taw = depth(1000 * (fc-wp) * zr, "TAW")
    return taw, min(taw, max(0, 1000 * (fc-theta) * zr))

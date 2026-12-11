from math import acos, cos, exp, isfinite, log, pi, radians, sin, sqrt, tan

from .contracts import IrrigationRecommendation
from .decision import _recommend


def et0_fao56(day, latitude, elevation_m, t_min_c, t_max_c, dewpoint_c, wind_10m_ms, solar_mj_m2):
    """Daily FAO-56 Penman–Monteith, G=0, actual vapor pressure from dewpoint."""
    values = (latitude, elevation_m, t_min_c, t_max_c, dewpoint_c, wind_10m_ms, solar_mj_m2)
    if any(v is None for v in values):
        return None
    if (not all(isfinite(v) for v in values) or not -90 < latitude < 90
            or not -90 < t_min_c <= t_max_c < 70 or not -90 < dewpoint_c <= t_max_c
            or wind_10m_ms < 0 or solar_mj_m2 < 0 or not -500 <= elevation_m < 9000):
        raise ValueError("Invalid daily weather or geography for ET0")
    t = (t_min_c + t_max_c) / 2
    vapor = lambda temperature: .6108 * exp(17.27 * temperature / (temperature + 237.3))
    es = (vapor(t_min_c) + vapor(t_max_c)) / 2
    ea = vapor(dewpoint_c)
    delta = 4098 * vapor(t) / (t + 237.3) ** 2
    pressure = 101.3 * ((293 - .0065 * elevation_m) / 293) ** 5.26
    gamma = .000665 * pressure
    # FAO-56 log-height correction from the 10 m input to 2 m.
    u2 = wind_10m_ms * 4.87 / log(67.8 * 10 - 5.42)
    j = day.timetuple().tm_yday
    phi = radians(latitude)
    dr = 1 + .033 * cos(2 * pi * j / 365)
    declination = .409 * sin(2 * pi * j / 365 - 1.39)
    sunset = acos(max(-1, min(1, -tan(phi) * tan(declination))))
    ra = (24 * 60 / pi) * .0820 * dr * (sunset * sin(phi) * sin(declination) + cos(phi) * cos(declination) * sin(sunset))
    rso = (.75 + 2e-5 * elevation_m) * ra
    if rso <= 0:
        return None
    ratio = min(1, max(.3, solar_mj_m2 / rso))
    rnl = 4.903e-9 * ((t_max_c + 273.16)**4 + (t_min_c + 273.16)**4) / 2 * (.34 - .14 * sqrt(ea)) * (1.35 * ratio - .35)
    rn = .77 * solar_mj_m2 - rnl
    return max(0, (.408 * delta * rn + gamma * 900 / (t + 273) * u2 * max(0, es - ea))
               / (delta + gamma * (1 + .34 * u2)))


def weather_for_balance(forecast, effective_fraction=None, replay=False):
    if effective_fraction is not None and not 0 <= effective_fraction <= 1:
        raise ValueError("Effective rain fraction must be between 0 and 1")
    if not replay and (forecast.quality.get("freshness") != "fresh" or forecast.quality.get("synthetic")):
        raise ValueError("Weather data are stale or synthetic")
    result = []
    for row in forecast.data["daily"]:
        rain = row["precipitation_sum"]
        effective = 0.0 if rain == 0 else (
            rain * effective_fraction if rain is not None and effective_fraction is not None else None)
        result.append({"date": row["valid_at"][:10], "et0_mm": row["et0_fao_evapotranspiration"],
                       "precipitation_mm": rain, "effective_rain_mm": effective})
    return result


def water_recommendation(snapshot, source="field inputs", synthetic=False):
    diagnostics = {"by_date": {}}
    response = _recommend(snapshot, diagnostics)
    by_date = diagnostics.pop("by_date")
    response.update(diagnostics)
    gross = response["recommended_water_mm"]
    response["recommended_net_mm"] = None if gross is None else gross * snapshot["irrigation_efficiency"]
    response.update(crop=snapshot.get("crop"), growth_stage=snapshot.get("growth_stage"))
    rows = snapshot.get("weather") or []
    kc = snapshot.get("kc")
    response["water_needs"] = [{**row, "etc_mm": kc * row["et0_mm"]
                               if kc is not None and row.get("et0_mm") is not None else None}
                              for row in rows]
    for row in response["water_needs"]:
        balance = by_date.get(row["date"])
        row["water_balance"] = balance
        row["projected_deficit_mm"] = (
            balance["fields"]["final_deficit"]["value"] if balance is not None else None)
    return IrrigationRecommendation(data=response, source=source, timestamps={"as_of": snapshot.get("as_of_date")},
                                    units={"et0_mm":"mm/day","etc_mm":"mm/day","recommended_net_mm":"mm",
                                           "recommended_water_mm":"mm gross","recommended_volume_liters":"L",
                                           "estimated_duration_minutes":"min","projected_deficit_mm":"mm",
                                           "effective_rain_mm":"mm/day"},
                                    quality={"synthetic": synthetic, "uncertainty": "uncalibrated",
                                             "complete": not response["missing_inputs"]},
                                    limits=("Human agronomic approval required", "Projected deficits assume no new irrigation beyond documented inputs."))

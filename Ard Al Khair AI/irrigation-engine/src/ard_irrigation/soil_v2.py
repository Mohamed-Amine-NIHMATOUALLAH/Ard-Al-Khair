from .contracts import SoilMoistureForecast
from .forecast import FEATURES, STATIC, WEATHER, predict_moisture

REQUIRED_ORIGIN = ["sm_rootzone", "sm_surface", *WEATHER, *STATIC]


def feature_availability(forecast=None):
    daily = forecast.data["daily"] if forecast else []
    hourly = forecast.data["hourly"] if forecast else []
    equivalents = {"temperature_mean_c":"hourly temperature_2m", "relative_humidity_estimated":"hourly relative_humidity_2m",
                   "precipitation_mm":"precipitation_sum", "wind_speed_10m":"hourly wind_speed_10m",
                   "solar_radiation_mj":"shortwave_radiation_sum"}
    rows = {}
    for key in FEATURES:
        if key in WEATHER or key == "rain3":
            api = equivalents.get(key, "multiple precipitation_sum dates")
            section = hourly if api.startswith("hourly ") else daily
            field = "precipitation_sum" if key == "rain3" else api.split()[-1]
            rows[key] = {"availability":"non_equivalent_forecast", "api_candidate":api,
                         "candidate_values_present":any(row.get(field) is not None for row in section)}
        elif key.startswith("season_"):
            rows[key] = {"availability":"computable"}
        elif key in STATIC:
            rows[key] = {"availability":"requires_validated_static_grid"}
        else:
            rows[key] = {"availability":"requires_same_grid_smap_and_publication_time"}
    return rows


def soil_forecast(models, *, mode, history=None, weather=None):
    if mode not in {"replay", "observation"}:
        raise ValueError("Mode must be replay or observation")
    if mode == "replay":
        if not history or weather is not None:
            raise ValueError("Replay requires only historical observations")
        origin = max(row["date"] for row in history)
        return SoilMoistureForecast(data={"status":"replay", "predictions":predict_moisture(models, history)},
                                   timestamps={"origin_calendar_date":origin}, source="SMAP/ERA5-Land/Copernicus",
                                   units={"moisture":"m³/m³"}, quality={"operationally_validated":False})
    return SoilMoistureForecast(data={"status":"operational_not_validated", "predictions":None,
                                      "feature_availability":feature_availability(weather)},
                               source=weather.source if weather else "no weather",
                               units={"moisture":"m³/m³"}, quality={"operationally_validated":False},
                               limits=("No provider forecast is substituted for training observations.",
                                       "Availability and exact origin-day cutoff remain unverified."))

from pathlib import Path

import joblib
import numpy as np
import pandas as pd

WEATHER = ["temperature_mean_c", "relative_humidity_estimated", "wind_speed_10m",
           "precipitation_mm", "solar_radiation_mj"]
STATIC = ["altitude_mean_m", "altitude_std_m", "couverture_terre_pct"]
TARGET = "sm_rootzone"
FEATURES = [TARGET, "sm_surface", "root_lag1", "root_lag3", "root_delta1",
            "rain3", "season_sin", "season_cos", *WEATHER, *STATIC]


def make_features(frame, key="grid_id"):
    frame = frame.sort_values([key, "date"]).copy()
    group = frame.groupby(key, sort=False)
    for lag in (1, 3):
        elapsed = (frame.date - group.date.shift(lag)).dt.days
        frame[f"root_lag{lag}"] = group[TARGET].shift(lag).where(elapsed == lag)
    frame["root_delta1"] = frame[TARGET] - frame.root_lag1
    rain1 = group.precipitation_mm.shift(1)
    rain2 = group.precipitation_mm.shift(2)
    contiguous = (frame.date - group.date.shift(2)).dt.days == 2
    frame["rain3"] = (frame.precipitation_mm + rain1 + rain2).where(contiguous)
    angle = 2 * np.pi * (frame.date.dt.day_of_year - 1) / 365.2425
    frame["season_sin"], frame["season_cos"] = np.sin(angle), np.cos(angle)
    return frame


def predict_artifact(artifact, features):
    current = features[TARGET].to_numpy()
    algorithm = artifact["algorithm"]
    if algorithm == "persistence":
        return current
    if algorithm == "climatology":
        month = (features.date + pd.to_timedelta(artifact["horizon_hours"], unit="h")).dt.month
        return month.map(artifact["monthly"]).fillna(artifact["mean"]).to_numpy()
    predicted_change = artifact["estimator"].predict(features[FEATURES].to_numpy())
    return np.clip(current + predicted_change, 0, 1)


def load_models(directory):
    """Load only trusted artifacts produced by this project."""
    return {hours: joblib.load(Path(directory) / f"moisture_{hours}h.joblib")
            for hours in (24, 48, 72)}


def predict_moisture(models, history):
    """Use one location's completed daily observations through the forecast origin."""
    frame = pd.DataFrame(history)
    required = {"date", TARGET, "sm_surface", *WEATHER, *STATIC}
    if len(frame) < 4 or not required.issubset(frame.columns):
        raise ValueError("Four daily observations and all input columns are required")
    frame = frame.assign(grid_id=0)
    frame["date"] = pd.to_datetime(frame.date, format="%Y-%m-%d")
    if frame.date.duplicated().any() or not (frame.date == frame.date.dt.normalize()).all():
        raise ValueError("One observation per calendar day is required")
    features = make_features(frame).tail(1)
    values = features[FEATURES].to_numpy(dtype=float)
    moisture = features[[TARGET, "sm_surface", "root_lag1", "root_lag3"]].to_numpy()
    if not np.isfinite(values).all() or not ((0 <= moisture) & (moisture <= 1)).all():
        raise ValueError("Recent consecutive daily moisture, rainfall and origin features are required")
    return {hours: {"volumetric_m3_m3": float(predict_artifact(artifact, features)[0]),
                    "model_version": artifact["version"],
                    "validation_abs_error_p90_m3_m3": artifact["validation_abs_error_p90"]}
            for hours, artifact in models.items()}

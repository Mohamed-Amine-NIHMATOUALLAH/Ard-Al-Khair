"""Public scientific functions. The V1 artifact input contract is retrospective."""
from copy import deepcopy
from dataclasses import replace
from datetime import UTC, datetime
from hashlib import sha256
import json
from pathlib import Path
from collections.abc import Mapping

import numpy as np
import pandas as pd

from .agronomy import water_recommendation
from .forecast import FEATURES, STATIC, TARGET, WEATHER, load_models as _load_models, make_features
from .soil_v2 import soil_forecast
from .weather import MockWeatherProvider, OpenMeteoProvider, Point, WeatherError, WeatherNormalizer, WeatherProvider

__all__ = ["collect_weather", "prepare_features", "load_models", "predict_moisture",
           "calculate_water_needs", "recommend_irrigation", "simulate_scenario"]

HORIZONS = {24: "lightgbm", 48: "persistence", 72: "persistence"}


def collect_weather(point: Point, *, provider: WeatherProvider | None = None,
                    archive_dir: Path | None = None, replay_at: datetime | None = None):
    """Validate and optionally archive the exact provider payload and its reception time."""
    provider = OpenMeteoProvider() if provider is None else provider
    envelope = provider.fetch(point)
    if replay_at is not None and (not isinstance(provider, MockWeatherProvider) or replay_at.utcoffset() is None):
        raise ValueError("An explicit timezone-aware replay clock is only valid with a fixture")
    current, forecast = WeatherNormalizer().normalize(envelope, now=replay_at)
    if not isinstance(provider, MockWeatherProvider) and forecast.quality["freshness"] != "fresh":
        raise WeatherError("Live data did not pass freshness validation")
    archived = None
    if archive_dir is not None:
        received = datetime.fromisoformat(envelope["retrieved_at"]).astimezone(UTC)
        encoded = json.dumps(envelope, ensure_ascii=False, sort_keys=True, allow_nan=False).encode("utf-8")
        digest = sha256(encoded).hexdigest()
        folder = Path(archive_dir) / received.date().isoformat()
        folder.mkdir(parents=True, exist_ok=True)
        archived = folder / f"{digest}.json"
        try:
            with archived.open("xb") as handle:
                handle.write(encoded)
        except FileExistsError:
            if archived.read_bytes() != encoded:
                raise WeatherError("Existing weather archive entry has a different hash")
    return {"current":current, "forecast":forecast, "archive":str(archived) if archived else None}


def prepare_features(records, *, key="grid_id"):
    """Construct the V1 retrospective design matrix without imputation or target columns."""
    frame = pd.DataFrame(records).copy()
    required = {key, "date", TARGET, "sm_surface", *WEATHER, *STATIC}
    if frame.empty or not required.issubset(frame):
        raise ValueError("Daily observations from the scientific data contract are required")
    frame["date"] = pd.to_datetime(frame.date, format="%Y-%m-%d", errors="raise")
    if (isinstance(frame.date.dtype, pd.DatetimeTZDtype) or frame.date.isna().any()
            or not frame.date.eq(frame.date.dt.normalize()).all()
            or frame[key].isna().any() or frame.duplicated([key, "date"]).any()):
        raise ValueError("Use unique daily calendar dates per cell")
    fields = [TARGET, "sm_surface", *WEATHER, *STATIC]
    for field in fields:
        frame[field] = pd.to_numeric(frame[field], errors="raise").astype(float)
    values = frame[fields].to_numpy()
    if np.isinf(values).any():
        raise ValueError("Infinite inputs are invalid")
    for field, lower, upper in ((TARGET,0,1), ("sm_surface",0,1), ("relative_humidity_estimated",0,100),
                                ("couverture_terre_pct",0,100), ("precipitation_mm",0,np.inf),
                                ("solar_radiation_mj",0,np.inf), ("wind_speed_10m",0,np.inf),
                                ("altitude_std_m",0,np.inf)):
        if not frame[field].dropna().between(lower, upper).all():
            raise ValueError(f"Out of range: {field}")
    return make_features(frame, key=key)[[key, "date", *FEATURES]]


def load_models(directory, manifest):
    """Verify the separately trusted SHA-256 manifest before deserializing the frozen V1 models."""
    directory = Path(directory)
    expected = {name.replace("\\", "/").rsplit("/", 1)[-1]: digest for name, digest
                in json.loads(Path(manifest).read_text(encoding="utf-8-sig")).items()}
    names = {f"moisture_{hours}h.joblib" for hours in HORIZONS}
    if expected.keys() != names:
        raise ValueError("Three V1 model hashes required")
    for name in sorted(names):
        if sha256((directory / name).read_bytes()).hexdigest() != expected[name]:
            raise ValueError(f"SHA-256 mismatch for {name}")
    models = _load_models(directory)
    for hours, artifact in models.items():
        if (artifact["algorithm"] != HORIZONS[hours] or artifact["horizon_hours"] != hours
                or artifact["features"] != FEATURES):
            raise ValueError(f"V1 model metadata mismatch for {hours}h")
    return models


def predict_moisture(models, *, mode, history=None, weather=None):
    """Replay a single grid or return diagnostic availability for operational use."""
    if mode == "replay" and history is not None:
        history = [dict(row) for row in history]
        identifiers = [row.get("grid_id") for row in history]
        if any(item is None for item in identifiers) or len(set(identifiers)) != 1:
            raise ValueError("Replay requires one identified grid")
        prepare_features(history)
        if any(not isinstance(row["date"], str) for row in history):
            history = [{**row, "date":pd.Timestamp(row["date"]).date().isoformat()} for row in history]
    result = soil_forecast(models, mode=mode, history=history, weather=weather)
    if mode == "replay":
        result = replace(result, limits=(*result.limits, "Validation p90 is a descriptive error quantile; test coverage was below 90%."))
    return result


def recommend_irrigation(snapshot: Mapping, *, source="field inputs", synthetic=False):
    """Require crop and stage for dose recommendations and propagate missing inputs."""
    data = dict(snapshot)
    missing = [key for key in ("crop", "growth_stage") if not data.get(key)]
    if not missing:
        return water_recommendation(data, source=source, synthetic=synthetic)
    # Kc cannot be interpreted or applied without an identified crop and stage.
    result = water_recommendation({**data,"kc":None}, source=source, synthetic=synthetic)
    result.data["missing_inputs"].extend(missing)
    if data.get("kc") is not None:
        result.data["missing_inputs"].remove("kc")
    return result


def calculate_water_needs(snapshot: Mapping, *, source="field inputs", synthetic=False):
    """Return the balance, daily ET0/ETc, RAW/TAW and the dose when all inputs permit it."""
    return recommend_irrigation(snapshot, source=source, synthetic=synthetic)


def simulate_scenario(base: Mapping, scenarios: Mapping[str, Mapping], *, synthetic=False):
    """Recalculate independent alternatives. The dose range is a sensitivity result, not a probability interval."""
    if not scenarios:
        raise ValueError("Supply at least one named alternative")
    baseline = recommend_irrigation(deepcopy(dict(base)), synthetic=synthetic)
    alternatives = {name:recommend_irrigation(deepcopy({**base, **changes}), synthetic=synthetic).to_dict()
                    for name, changes in scenarios.items()}
    entries = [item["data"] for item in alternatives.values()]
    doses = [entry["recommended_water_mm"] if entry["irrigation_recommended"] else 0.0
             for entry in entries if entry["irrigation_recommended"] is not None]
    return {"baseline":baseline.to_dict(), "alternatives":alternatives,
            "gross_dose_mm_range":[min(doses), max(doses)] if doses else None,
            "complete_alternatives":len(doses), "total_alternatives":len(entries),
            "uncertainty":"user-defined scenario sensitivity; no probability coverage"}

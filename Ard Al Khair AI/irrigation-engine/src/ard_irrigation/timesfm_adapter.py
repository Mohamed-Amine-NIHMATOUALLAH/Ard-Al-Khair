"""Offline adapter for the frozen TimesFM 2.5 A06 configuration."""
from __future__ import annotations

from datetime import date, datetime, timedelta, timezone
from hashlib import sha256
import json
import os
from pathlib import Path
from threading import RLock

import numpy as np

PROTOCOL_SHA256 = "dc3a69d6f427a637653a64bc4f49228bfd33eaa6a3997a713bce4a3a795c6533"
HORIZONS_HOURS = (24, 48, 72)
CONTEXT_DAYS = 512
MODEL_ID = "google/timesfm-2.5-200m-pytorch"
MODEL_REVISION = "1d952420fba87f3c6dee4f240de0f1a0fbc790e3"
_MODEL_CACHE: dict[tuple[str, str], object] = {}
_MODEL_LOCK = RLock()


def _utc_datetime(value: str | datetime, name: str) -> datetime:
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


def _utc_iso(value: datetime) -> str:
    return value.astimezone(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")


def history_fingerprint(history: list[dict]) -> str:
    normalized = []
    for row in history:
        normalized.append({
            "observation_date": _utc_iso(_utc_datetime(row["observation_date"], "observation_date")),
            "available_at": _utc_iso(_utc_datetime(row["available_at"], "available_at")),
            "soil_moisture_rootzone_m3_m3": float(row["soil_moisture_rootzone_m3_m3"]),
            "unit": row["unit"],
            "source": row["source"],
            "measurement_scope": row["measurement_scope"],
            "quality": row.get("quality"),
            "provenance": row.get("provenance"),
            "cell_id": row.get("cell_id"),
            "granule_id": row.get("granule_id"),
            "spatial_resolution_m": (
                None if row.get("spatial_resolution_m") is None
                else float(row["spatial_resolution_m"])
            ),
            "latitude": None if row.get("latitude") is None else float(row["latitude"]),
            "longitude": None if row.get("longitude") is None else float(row["longitude"]),
            "soil_moisture_surface_m3_m3": (
                None if row.get("soil_moisture_surface_m3_m3") is None
                else float(row["soil_moisture_surface_m3_m3"])
            ),
        })
    encoded = json.dumps(normalized, sort_keys=True, ensure_ascii=False, allow_nan=False,
                         separators=(",", ":")).encode("utf-8")
    return sha256(encoded).hexdigest()


class TimesFMAdapter:
    """Validate regional daily inputs and return raw plus A06-qualified quantiles."""

    def __init__(self, protocol_path: str | Path | None = None, *, model=None):
        root = Path(__file__).resolve().parents[2]
        configured_protocol = protocol_path or os.environ.get("ARD_TIMESFM_PROTOCOL_PATH")
        self.protocol_path = self._configured_path(
            configured_protocol,
            root / "v4_research" / "experiments" / "accelerated_timesfm_a06_frozen" / "protocol.json",
            root,
        )
        try:
            protocol_bytes = self.protocol_path.read_bytes()
        except OSError as exc:
            raise FileNotFoundError(f"Frozen TimesFM protocol not found: {self.protocol_path}") from exc
        if sha256(protocol_bytes).hexdigest() != PROTOCOL_SHA256:
            raise ValueError("Frozen TimesFM protocol SHA-256 mismatch")
        self.protocol = json.loads(protocol_bytes)
        if (self.protocol.get("model_id") != "google/timesfm-2.5-200m-pytorch"
                or self.protocol.get("parameter_count") != 231_289_280
                or self.protocol.get("context_days") != CONTEXT_DAYS
                or tuple(self.protocol.get("horizons_hours", ())) != HORIZONS_HOURS
                or self.protocol.get("automatic_recommendation_authorized") is not False
                or self.protocol.get("operational_validation") is not False):
            raise ValueError("Frozen TimesFM protocol does not match the reviewed A06 configuration")
        revision_dir = (
            root / "v4_research" / "models" / "pretrained" / "timesfm_2p5" / MODEL_REVISION
        )
        self.model_directory = self._configured_path(
            os.environ.get("ARD_TIMESFM_MODEL_DIR"), revision_dir, root
        )
        self.weights_manifest_path = self._configured_path(
            os.environ.get("ARD_TIMESFM_WEIGHTS_MANIFEST"),
            root / "configs" / "timesfm_weights_manifest.json",
            root,
        )
        self._injected_model = model

    @staticmethod
    def _configured_path(value: str | Path | None, default: Path, root: Path) -> Path:
        if value is None or not str(value).strip():
            return default.resolve()
        configured = Path(value).expanduser()
        return (configured if configured.is_absolute() else root / configured).resolve()

    def _verify_model_assets(self) -> None:
        try:
            manifest = json.loads(self.weights_manifest_path.read_text(encoding="utf-8"))
        except OSError as exc:
            raise FileNotFoundError(
                f"TimesFM weight manifest not found: {self.weights_manifest_path}"
            ) from exc
        except json.JSONDecodeError as exc:
            raise ValueError("TimesFM weight manifest is not valid JSON") from exc
        if manifest.get("model_id") != MODEL_ID or manifest.get("model_revision") != MODEL_REVISION:
            raise ValueError("TimesFM weight manifest does not match the frozen model revision")
        files = manifest.get("files")
        if not isinstance(files, dict):
            raise ValueError("TimesFM weight manifest has no file integrity records")
        for name in ("config.json", "model.safetensors"):
            record = files.get(name)
            if not isinstance(record, dict):
                raise ValueError(f"TimesFM weight manifest is missing {name}")
            path = self.model_directory / name
            try:
                size = path.stat().st_size
            except OSError as exc:
                raise FileNotFoundError(f"TimesFM model asset not found: {path}") from exc
            if size != record.get("bytes"):
                raise ValueError(f"TimesFM asset size mismatch: {name}")
            digest = sha256()
            with path.open("rb") as model_file:
                for chunk in iter(lambda: model_file.read(1024 * 1024), b""):
                    digest.update(chunk)
            if digest.hexdigest() != record.get("sha256"):
                raise ValueError(f"TimesFM asset SHA-256 mismatch: {name}")

    def _model(self):
        if self._injected_model is not None:
            return self._injected_model
        if not self.model_directory.is_dir():
            raise FileNotFoundError(f"Local TimesFM weights not found: {self.model_directory}")
        cache_key = (str(self.model_directory), PROTOCOL_SHA256)
        with _MODEL_LOCK:
            if cache_key in _MODEL_CACHE:
                return _MODEL_CACHE[cache_key]
            self._verify_model_assets()
            try:
                import torch
                import timesfm
            except ImportError as exc:
                raise RuntimeError("The configured environment is missing TimesFM or PyTorch") from exc
            torch.set_num_threads(2)
            torch.manual_seed(37)
            torch.set_float32_matmul_precision("highest")
            model = timesfm.TimesFM_2p5_200M_torch.from_pretrained(
                str(self.model_directory), local_files_only=True, torch_compile=False
            )
            model.model.to("cpu")
            model.model.eval()
            parameter_count = sum(parameter.numel() for parameter in model.model.parameters())
            if parameter_count != self.protocol["parameter_count"]:
                raise ValueError(f"TimesFM parameter count mismatch: {parameter_count}")
            if any(parameter.device.type != "cpu" for parameter in model.model.parameters()):
                raise ValueError("TimesFM A06 inference must run on CPU")
            config = self.protocol["forecast_config"]
            model.compile(timesfm.ForecastConfig(**config))
            _MODEL_CACHE[cache_key] = model
            return model

    @staticmethod
    def _validate_history(history: list[dict], calculation_at: datetime) -> tuple[list[float], list[dict]]:
        if not isinstance(history, list) or len(history) != CONTEXT_DAYS:
            raise ValueError(f"Exactly {CONTEXT_DAYS} daily observations are required")
        values: list[float] = []
        normalized: list[dict] = []
        previous_day: date | None = None
        required = ("observation_date", "available_at", "soil_moisture_rootzone_m3_m3",
                    "unit", "source", "measurement_scope")
        for index, row in enumerate(history):
            if not isinstance(row, dict) or any(row.get(key) is None for key in required):
                raise ValueError(f"Observation {index} is missing required provenance fields")
            observed_at = _utc_datetime(row["observation_date"], "observation_date")
            if (observed_at.hour, observed_at.minute, observed_at.second, observed_at.microsecond) != (0, 0, 0, 0):
                raise ValueError("Daily observation dates must be UTC midnight")
            observed_day = observed_at.date()
            if previous_day is not None and observed_day != previous_day + timedelta(days=1):
                raise ValueError("History dates must be strictly consecutive and ordered")
            previous_day = observed_day
            available_at = _utc_datetime(row["available_at"], "available_at")
            if available_at < observed_at:
                raise ValueError("An observation cannot be available before it is observed")
            if available_at > calculation_at:
                raise ValueError("Future or not-yet-available observations are not permitted")
            if row["unit"] != "m3/m3":
                raise ValueError("Root-zone soil moisture unit must be m3/m3")
            if row["measurement_scope"] != "regional":
                raise ValueError("The TimesFM input contract requires regional SMAP-scale observations")
            if not isinstance(row["source"], str) or not row["source"].strip():
                raise ValueError("Observation source is required")
            value = row["soil_moisture_rootzone_m3_m3"]
            if isinstance(value, (bool, np.bool_)) or not isinstance(value, (int, float, np.number)) or not np.isfinite(value):
                raise ValueError("Soil-moisture values must be finite numbers")
            if not 0 <= value <= 1:
                raise ValueError("Soil-moisture values must be within [0, 1]")
            values.append(float(value))
            normalized.append({
                "observation_date": _utc_iso(observed_at),
                "available_at": _utc_iso(available_at),
                "soil_moisture_rootzone_m3_m3": float(value),
                "unit": row["unit"],
                "source": row["source"],
                "measurement_scope": row["measurement_scope"],
                "quality": row.get("quality"),
                "provenance": row.get("provenance"),
                "cell_id": row.get("cell_id"),
                "granule_id": row.get("granule_id"),
                "spatial_resolution_m": row.get("spatial_resolution_m"),
                "latitude": row.get("latitude"),
                "longitude": row.get("longitude"),
                "soil_moisture_surface_m3_m3": row.get("soil_moisture_surface_m3_m3"),
            })
        if previous_day is None or calculation_at.date() < previous_day:
            raise ValueError("Calculation time cannot precede the latest observation")
        return values, normalized

    def forecast(self, history: list[dict], *, calculation_at: str | datetime) -> dict:
        return self.forecast_batch([history], calculation_at=calculation_at)[0]

    def forecast_batch(self, histories: list[list[dict]], *, calculation_at: str | datetime) -> list[dict]:
        if not isinstance(histories, list) or not histories:
            raise ValueError("At least one history is required")
        issued_at = _utc_datetime(calculation_at, "calculation_at")
        validated = [self._validate_history(history, issued_at) for history in histories]
        model = self._model()
        batch_size = int(self.protocol["forecast_config"]["per_core_batch_size"])
        all_rows: list[dict] = []
        for start in range(0, len(validated), batch_size):
            original_batch = validated[start:start + batch_size]
            contexts = [np.asarray(values, dtype=np.float32).copy() for values, _ in original_batch]
            try:
                import torch
                with torch.inference_mode():
                    point_raw, full_raw = model.forecast(horizon=3, inputs=contexts)
            except ImportError as exc:
                raise RuntimeError("PyTorch is required for TimesFM inference") from exc
            point = np.asarray(point_raw, dtype=np.float64)
            full = np.asarray(full_raw, dtype=np.float64)
            requested = len(original_batch)
            if point.shape != (requested, 3):
                raise ValueError(f"TimesFM point output shape mismatch: {point.shape}")
            if full.shape != (requested, 3, 10):
                raise ValueError(f"TimesFM quantile output shape mismatch: {full.shape}")
            if not np.isfinite(point).all() or not np.isfinite(full).all():
                raise ValueError("TimesFM returned non-finite forecast values")
            quantile_indices = tuple(int(index) for index in self.protocol["quantile_indices"])
            selected = full[:, :, quantile_indices]
            if selected.shape != (requested, 3, 3):
                raise ValueError(f"Selected quantile output shape mismatch: {selected.shape}")
            if not np.array_equal(point, selected[:, :, 1]):
                raise ValueError("TimesFM point output is not exactly equivalent to Q50")
            median = np.clip(selected[:, :, 1], 0, 1)
            q10 = np.clip(np.minimum(selected[:, :, 0], median), 0, 1)
            q90 = np.clip(np.maximum(selected[:, :, 2], median), 0, 1)
            qualified = np.stack((q10, median, q90), axis=-1)
            if not np.all(qualified[:, :, 0] <= qualified[:, :, 1]) or not np.all(
                    qualified[:, :, 1] <= qualified[:, :, 2]):
                raise ArithmeticError("A06 endpoint qualification did not produce ordered quantiles")
            for offset, (_, normalized_history) in enumerate(original_batch):
                origin = _utc_datetime(normalized_history[-1]["observation_date"], "observation_date")
                raw_selected = selected[offset]
                result_rows = []
                for step, horizon in enumerate(HORIZONS_HOURS):
                    target_at = origin + timedelta(hours=horizon)
                    result_rows.append({
                        "valid_at": _utc_iso(target_at),
                        "horizon_hours": horizon,
                        "unit": "m3/m3",
                        "source": "TimesFM 2.5 zero-shot",
                        "measurement_scope": "regional",
                        "raw_point": float(point[offset, step]),
                        "raw_q10": float(raw_selected[step, 0]),
                        "raw_q50": float(raw_selected[step, 1]),
                        "raw_q90": float(raw_selected[step, 2]),
                        "raw_quantiles_all_10": [float(value) for value in full[offset, step]],
                        "q10": float(qualified[offset, step, 0]),
                        "q50": float(qualified[offset, step, 1]),
                        "q90": float(qualified[offset, step, 2]),
                        "endpoint_adjusted": bool(not np.array_equal(
                            raw_selected[step], qualified[offset, step]
                        )),
                    })
                all_rows.append({
                    "model_id": self.protocol["model_id"],
                    "model_revision": self.protocol["model_revision"],
                    "protocol_sha256": PROTOCOL_SHA256,
                    "context_days": CONTEXT_DAYS,
                    "calculation_at": _utc_iso(issued_at),
                    "origin_at": _utc_iso(origin),
                    "valid_until": _utc_iso(origin + timedelta(hours=HORIZONS_HOURS[-1])),
                    "latest_observation_available_at": normalized_history[-1]["available_at"],
                    "input_fingerprint": history_fingerprint(normalized_history),
                    "input_sources": sorted({row["source"] for row in normalized_history}),
                    "input_measurement_scope": "regional",
                    "latest_input_quality": normalized_history[-1]["quality"],
                    "latest_input_provenance": normalized_history[-1]["provenance"],
                    "quantile_levels": {"q10": 0.1, "q50": 0.5, "q90": 0.9},
                    "quantile_indices": list(quantile_indices),
                    "endpoint_policy": self.protocol["endpoint_policy"],
                    "forecast": result_rows,
                    "limits": [
                        "L’intervalle Q10–Q90 ne garantit pas une couverture probabiliste de 80 %.",
                        "La prévision régionale SMAP ne constitue pas une mesure de la parcelle.",
                        "Les horizons supérieurs à 72 heures ne sont pas validés.",
                        "La validation opérationnelle n’est pas acquise; aucune irrigation automatique n’est autorisée.",
                    ],
                })
        if len(all_rows) != len(histories):
            raise ArithmeticError("TimesFM batch output count differs from requested history count")
        return all_rows

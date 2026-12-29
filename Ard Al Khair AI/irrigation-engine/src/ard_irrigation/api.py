"""FastAPI boundary for the existing A07/A08 scientific components."""
from __future__ import annotations

from collections import OrderedDict
from contextlib import asynccontextmanager
from datetime import datetime, timedelta
import json
import logging
from math import isfinite, pi, sin
import os
from pathlib import Path
from threading import Thread
from threading import RLock
from typing import Any, Literal

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse, RedirectResponse
from pydantic import BaseModel, ConfigDict, Field

from .a07_contracts import A07CalculationRequest, dashboard_contract, validate_request_context
from .a08_data_assembly import assemble_a07_calculation_request, qualify_local_measurement
from .agronomy import water_recommendation
from .planning import propose_schedule
from .recalculation import recalculate_snapshot
from .recommendation_engine import recommendation_from_snapshot
from .scenario_comparison import compare_scenarios
from .timesfm_adapter import CONTEXT_DAYS, HORIZONS_HOURS, PROTOCOL_SHA256, TimesFMAdapter, history_fingerprint

logger = logging.getLogger(__name__)
PROJECT_ROOT = Path(__file__).resolve().parents[2]
DATA_REPORT = PROJECT_ROOT / "reports" / "a080_data_sources_report.json"


class CalculationInput(BaseModel):
    model_config = ConfigDict(extra="forbid")

    calculation_request: A07CalculationRequest
    field_rootzone_measurement: dict[str, Any] | None = None
    regional_history_contract: dict[str, Any] | None = None
    irrigation_history_verified: bool = False
    effective_rain_mm_by_date: dict[str, float] = Field(default_factory=dict)
    forecast: dict[str, Any] | None = None
    metadata: dict[str, Any] = Field(default_factory=dict)


class ScheduleInput(BaseModel):
    model_config = ConfigDict(extra="forbid")

    mode: Literal["simulation", "historical", "operational"]
    recommendation: dict[str, Any]
    available_slots: list[dict[str, Any]] = Field(default_factory=list)
    now: datetime
    constraints: dict[str, Any] = Field(default_factory=dict)
    desired_window: dict[str, str] | None = None
    valid_until: datetime | None = None
    synthetic: bool = False


class RecalculationInput(BaseModel):
    model_config = ConfigDict(extra="forbid")

    previous_snapshot: dict[str, Any]
    current_snapshot: dict[str, Any]
    previous_recommendation: dict[str, Any]
    existing_plan: dict[str, Any] | None = None
    previous_forecast: dict[str, Any] | None = None
    current_moisture_history: list[dict[str, Any]] = Field(default_factory=list)
    calculation_at: datetime
    significance_thresholds: dict[str, float]
    mode: Literal["simulation", "historical", "operational"]
    data_quality: dict[str, Any] = Field(default_factory=dict)
    synthetic: bool = True


class ScenariosInput(BaseModel):
    model_config = ConfigDict(extra="forbid")

    calculation: CalculationInput
    alternatives: dict[str, dict[str, Any]]


class DashboardResponse(BaseModel):
    model_config = ConfigDict(extra="forbid")

    schema_version: Literal["a07.v1"]
    metadata: dict[str, Any]
    parcel_context: dict[str, Any] | None = None
    current_conditions: dict[str, Any] | None = None
    soil_moisture_history: list[dict[str, Any]] = Field(default_factory=list)
    soil_moisture_forecast: list[dict[str, Any]] | dict[str, Any] = Field(default_factory=list)
    evapotranspiration_series: list[dict[str, Any]] = Field(default_factory=list)
    precipitation_series: list[dict[str, Any]] = Field(default_factory=list)
    water_needs_series: list[dict[str, Any]] = Field(default_factory=list)
    irrigation_threshold: dict[str, Any] | None = None
    recommendation: dict[str, Any] | None = None
    planning_proposal: dict[str, Any] | None = None
    recalculation: dict[str, Any] | None = None
    scenario_comparison: dict[str, Any] | None = None
    model_information: dict[str, Any] | None = None
    data_quality: dict[str, Any] | None = None
    warnings: list[Any] = Field(default_factory=list)
    limitations: list[Any] = Field(default_factory=list)


class ApiErrorDetail(BaseModel):
    code: str
    message_fr: str
    details: list[dict[str, Any]]


class ApiErrorResponse(BaseModel):
    error: ApiErrorDetail


class HealthResponse(BaseModel):
    status: Literal["healthy"]
    service: str
    schema_version: Literal["a07.v1"]
    scientific_software_ready: bool
    integration_ready: bool
    operationally_validated: bool
    operational_inputs_ready: bool
    blocker_codes: list[str]
    timesfm_loaded: bool


class ModelInfoResponse(BaseModel):
    model_id: str
    model_revision: str
    parameter_count: int
    context_days: int
    horizons_hours: list[int]
    protocol_sha256: str
    weights_available_locally: bool
    weights_loaded: bool
    inference_device: str
    automatic_irrigation_authorized: bool
    operationally_validated: bool


class DataStatusResponse(BaseModel):
    readiness: dict[str, Any]
    sources: dict[str, Any]
    evidence_as_of_utc: str
    message_fr: str


class IrrigationRuntime:
    """One lazy adapter/model per process and a bounded forecast cache."""

    def __init__(self) -> None:
        self._adapter: TimesFMAdapter | None = None
        self._model_loaded = False
        self._forecasts: OrderedDict[str, dict[str, Any]] = OrderedDict()
        self._lock = RLock()

    def adapter(self) -> TimesFMAdapter:
        with self._lock:
            if self._adapter is None:
                self._adapter = TimesFMAdapter()
            return self._adapter

    @property
    def model_loaded(self) -> bool:
        return self._model_loaded

    def model_info(self) -> dict[str, Any]:
        adapter = self.adapter()
        return {
            "model_id": adapter.protocol["model_id"],
            "model_revision": adapter.protocol["model_revision"],
            "parameter_count": adapter.protocol["parameter_count"],
            "context_days": CONTEXT_DAYS,
            "horizons_hours": list(HORIZONS_HOURS),
            "protocol_sha256": PROTOCOL_SHA256,
            "weights_available_locally": adapter.model_directory.is_dir(),
            "weights_loaded": self.model_loaded,
            "inference_device": "cpu",
            "automatic_irrigation_authorized": False,
            "operationally_validated": False,
        }

    def forecast(
        self, history: list[dict[str, Any]], calculation_at: str | datetime
    ) -> dict[str, Any]:
        fingerprint = history_fingerprint(history)
        issued_at = (
            datetime.fromisoformat(calculation_at.replace("Z", "+00:00"))
            if isinstance(calculation_at, str) else calculation_at
        )
        if not isinstance(issued_at, datetime) or issued_at.utcoffset() != timedelta(0):
            raise ValueError("calculation_at must be a timezone-aware UTC timestamp")
        with self._lock:
            cached = self._forecasts.get(fingerprint)
            if cached is not None:
                valid_until = datetime.fromisoformat(cached["valid_until"].replace("Z", "+00:00"))
                if issued_at < valid_until:
                    self._forecasts.move_to_end(fingerprint)
                    return {**cached, "cache_status": "reused"}
                return {
                    "status": "ABSTAINED",
                    "reason_code": "forecast_expired_without_new_moisture",
                    "explanation_fr": [
                        "La prévision a atteint sa limite de validité et aucune nouvelle observation d’humidité n’est disponible."
                    ],
                    "input_fingerprint": fingerprint,
                    "cache_status": "expired",
                }
            forecast = self.adapter().forecast(history, calculation_at=issued_at)
            self._model_loaded = True
            forecast["cache_status"] = "computed"
            self._forecasts[fingerprint] = forecast
            while len(self._forecasts) > 64:
                self._forecasts.popitem(last=False)
            return forecast


runtime = IrrigationRuntime()


@asynccontextmanager
async def _lifespan(_: FastAPI):
    worker = None
    thread = None
    if os.environ.get("ARD_AMQP_ENABLED", "").lower() == "true":
        from .amqp_worker import AmqpWorker, WorkerSettings

        worker = AmqpWorker(WorkerSettings.from_env())
        thread = Thread(target=worker.run, name="ard-irrigation-amqp", daemon=True)
        thread.start()
        logger.info("Started AMQP worker in the FastAPI process")
    try:
        yield
    finally:
        if worker is not None and thread is not None:
            worker.stop()
            thread.join(timeout=20)


app = FastAPI(
    title="ARD AL KHAIR — Moteur scientifique d’irrigation",
    version="1.0.0",
    description=(
        "API de démonstration et d’intégration du contrat a07.v1. "
        "Les résultats synthétiques ne sont pas des recommandations agricoles réelles. "
        "L’API ne commande aucun équipement."
    ),
    docs_url="/docs",
    redoc_url="/redoc",
    openapi_url="/openapi.json",
    lifespan=_lifespan,
)


@app.get("/", include_in_schema=False)
def root() -> RedirectResponse:
    return RedirectResponse(url="/docs", status_code=307)


def _report() -> dict[str, Any]:
    try:
        return json.loads(DATA_REPORT.read_text(encoding="utf-8-sig"))
    except (OSError, json.JSONDecodeError) as exc:
        raise RuntimeError("Le rapport de disponibilité A08.0 est absent ou invalide.") from exc


def _operational_status() -> dict[str, Any]:
    report = _report()
    sources = report["sources"]
    daily_count = sources["smap"]["local_cache"]["qualified_daily_observations_for_timesfm"]
    cache = sources["smap"]["local_cache"]
    issue_at = sources["open_meteo"]["issue_at"]
    max_age = cache["configured_max_age_hours"]
    observation_age = cache["age_hours_at_latest_weather_capture"]
    ready = (
        daily_count == CONTEXT_DAYS
        and observation_age <= max_age
        and issue_at is not None
        and sources["open_meteo"]["strict_operational_freshness"] == "QUALIFIED"
    )
    blockers = []
    if daily_count != CONTEXT_DAYS:
        blockers.append("regional_history_512_daily_observations_unavailable")
    if observation_age > max_age:
        blockers.append("smap_observation_cache_stale")
    if issue_at is None:
        blockers.append("trusted_weather_issue_at_unavailable")
    if sources["open_meteo"]["strict_operational_freshness"] != "QUALIFIED":
        blockers.append("weather_strict_freshness_unqualified")
    return {
        "scientific_software_ready": report["readiness"]["scientific_software_ready"]["value"],
        "integration_ready": True,
        "operationally_validated": report["readiness"]["operationally_validated"]["value"],
        "operational_inputs_ready": ready,
        "blocker_codes": blockers,
    }


def _validate_input(body: CalculationInput) -> dict[str, Any]:
    request = body.calculation_request
    data = request if isinstance(request, dict) else request
    validate_request_context(data)
    return data


def _is_operational(data: dict[str, Any]) -> bool:
    return data["context"]["mode"] == "operational"


def _abstention(
    section: str,
    reason_codes: list[str],
    explanation: list[str],
    *,
    mode: str,
    additional_sections: dict[str, Any] | None = None,
) -> dict[str, Any]:
    payload = {
        "status": "ABSTAINED",
        "decision": "INSUFFICIENT_DATA",
        "reason_codes": reason_codes,
        "explanation_fr": explanation,
        "automatic_recommendation_authorized": False,
        "human_confirmation_required": True,
    }
    return dashboard_contract(
        metadata={"mode": mode, "operationally_validated": False},
        warnings=[*explanation],
        **(additional_sections or {}),
        **{section: payload},
    )


def _operational_abstention(
    section: str,
    mode: str,
    body: CalculationInput | None = None,
    request: dict[str, Any] | None = None,
) -> dict[str, Any]:
    status = _operational_status()
    reason_codes = list(status["blocker_codes"])
    explanations = [
        "Le moteur opérationnel s’abstient : les sources ne fournissent pas les entrées qualifiées requises.",
        "Aucune observation SMAP quotidienne ni heure d’émission météo n’est inventée ou substituée.",
    ]
    if body is not None and request is not None:
        assembly = assemble_a07_calculation_request(
            context=request["context"],
            agronomy=request["agronomy"],
            regional_history=request["soil_moisture"],
            regional_history_contract=body.regional_history_contract,
            field_rootzone_measurement=body.field_rootzone_measurement,
            weather_records=request["weather"],
            irrigation_history=request["irrigation_history"],
            irrigation_history_verified=body.irrigation_history_verified,
        )
        if section == "soil_moisture_forecast":
            regional_codes = assembly["regional_history_quality"]["reason_codes"]
            reason_codes = list(regional_codes)
            explanations = [
                message for code, message in zip(
                    assembly["readiness"]["abstention_reasons"],
                    assembly["readiness"]["explanation_fr"],
                ) if code in regional_codes
            ] + ["Prévision indisponible tant que l’historique régional qualifié de cette parcelle manque."]
        else:
            reason_codes.extend(assembly["readiness"]["abstention_reasons"])
            explanations = assembly["readiness"]["explanation_fr"] + explanations
    additional_sections = {}
    if request is not None:
        additional_sections["soil_moisture_history"] = _soil_moisture_history(
            request["soil_moisture"]
        )
    if body is not None and request is not None:
        additional_sections["irrigation_threshold"] = _irrigation_threshold_payload(
            {},
            _snapshot(body, request),
        )
    return _abstention(
        section,
        list(dict.fromkeys(reason_codes)),
        list(dict.fromkeys(explanations)),
        mode=mode,
        additional_sections=additional_sections,
    )


def _local_measurement_is_qualified(measurement: Any, parcel_id: str, calculation_at: str) -> bool:
    qualified, _ = qualify_local_measurement(
        measurement, parcel_id=parcel_id, calculation_at=calculation_at
    )
    return qualified is not None


def _snapshot(body: CalculationInput, request: dict[str, Any]) -> dict[str, Any]:
    context = request["context"]
    agronomy = request["agronomy"]
    measurement = body.field_rootzone_measurement
    measured = _local_measurement_is_qualified(
        measurement, context["parcel_id"], context["calculation_at"]
    )
    weather = []
    for row in request["weather"]:
        valid_at = row["valid_at"]
        row_date = valid_at[:10]
        precipitation = row.get("precipitation_mm")
        effective = body.effective_rain_mm_by_date.get(row_date)
        if effective is None and precipitation == 0:
            effective = 0.0
        weather.append({
            "date": row_date,
            "et0_mm": row.get("reference_evapotranspiration_mm"),
            "precipitation_mm": precipitation,
            "effective_rain_mm": effective,
        })
    area_ha = agronomy.get("area_ha")
    flow_rate_m3_h = agronomy.get("flow_rate_m3_h")
    return {
        "parcel_id": context["parcel_id"],
        "as_of_date": context["calculation_at"][:10],
        "decision_date": context["calculation_at"][:10],
        "calculation_at": context["calculation_at"],
        "moisture_source": "field_rootzone" if measured else "regional_smap",
        "rootzone_moisture_m3_m3": measurement.get("soil_moisture_rootzone_m3_m3") if measured else None,
        "field_capacity_m3_m3": agronomy.get("field_capacity_m3_m3"),
        "wilting_point_m3_m3": agronomy.get("permanent_wilting_point_m3_m3"),
        "root_depth_m": agronomy.get("root_depth_m"),
        "depletion_fraction": agronomy.get("depletion_fraction"),
        "kc": agronomy.get("crop_coefficient"),
        "crop": agronomy.get("crop_type"),
        "growth_stage": agronomy.get("growth_stage"),
        "irrigation_efficiency": agronomy.get("irrigation_efficiency"),
        "area_m2": None if area_ha is None else area_ha * 10_000,
        "flow_liters_per_minute": None if flow_rate_m3_h is None else flow_rate_m3_h * 1000 / 60,
        "irrigation_method": agronomy.get("irrigation_method"),
        "irrigation_constraints": agronomy.get("irrigation_constraints"),
        "irrigation_history": request["irrigation_history"],
        "weather": weather,
    }


def _jsonable_snapshot(body: CalculationInput, request: dict[str, Any]) -> dict[str, Any]:
    snapshot = _snapshot(body, request)
    if body.metadata.get("synthetic") is True:
        snapshot["synthetic"] = True
    return snapshot


def _soil_moisture_history(rows: list[dict[str, Any]]) -> list[dict[str, Any]]:
    return [dict(row) for row in rows]


def _soil_moisture_trace(
    request: dict[str, Any], metadata: dict[str, Any]
) -> dict[str, Any]:
    rows = request["soil_moisture"]
    trace = {
        "observation_count": len(rows),
        "measurement_scope": "regional" if rows and all(
            row.get("measurement_scope") == "regional" for row in rows
        ) else None,
        "sources": sorted({row["source"] for row in rows}),
        "first_observation_at": rows[0]["observation_date"] if rows else None,
        "last_observation_at": rows[-1]["observation_date"] if rows else None,
    }
    if "historical_development" in metadata:
        trace["historical_development"] = metadata["historical_development"]
    return trace


def _irrigation_threshold_payload(
    calculation: dict[str, Any], snapshot: dict[str, Any]
) -> dict[str, Any]:
    fc = snapshot.get("field_capacity_m3_m3")
    wp = snapshot.get("wilting_point_m3_m3")
    depletion_fraction = snapshot.get("depletion_fraction")
    root_depth = snapshot.get("root_depth_m")
    valid_fc_wp = (
        isinstance(fc, (int, float))
        and not isinstance(fc, bool)
        and isfinite(fc)
        and 0 < fc <= 1
        and isinstance(wp, (int, float))
        and not isinstance(wp, bool)
        and isfinite(wp)
        and 0 <= wp < fc
    )
    valid_fraction = (
        isinstance(depletion_fraction, (int, float))
        and not isinstance(depletion_fraction, bool)
        and isfinite(depletion_fraction)
        and 0 < depletion_fraction <= 1
    )
    valid_root_depth = (
        isinstance(root_depth, (int, float))
        and not isinstance(root_depth, bool)
        and isfinite(root_depth)
        and root_depth > 0
    )
    threshold = (
        fc - depletion_fraction * (fc - wp)
        if valid_fc_wp and valid_fraction else None
    )
    taw = (
        1000 * (fc - wp) * root_depth
        if valid_fc_wp and valid_root_depth else None
    )
    raw = depletion_fraction * taw if taw is not None and valid_fraction else None
    return {
        "taw_mm": calculation.get("reserve_useful_mm", taw),
        "raw_mm": calculation.get("readily_available_mm", raw),
        "opening_deficit_mm": calculation.get("opening_deficit_mm"),
        "volumetric_threshold_m3_m3": threshold,
        "volumetric_threshold_formula": (
            "theta_FC - p * (theta_FC - theta_PWP)" if threshold is not None else None
        ),
        "volumetric_threshold_source": (
            "validated_agronomic_parameters" if threshold is not None else None
        ),
        "volumetric_threshold_scope": (
            "rootzone_agronomic_threshold" if threshold is not None else None
        ),
    }


def _model_metadata(mode: str, synthetic: bool) -> dict[str, Any]:
    return {
        "mode": mode,
        "data_origin": "synthetic" if synthetic else "historical" if mode == "historical" else "provided",
        "synthetic_or_historical": synthetic or mode == "historical",
        "scientific_software_ready": True,
        "integration_ready": True,
        "operationally_validated": False,
        "automatic_actuation_authorized": False,
    }


@app.exception_handler(RequestValidationError)
async def request_validation_error(_: Request, exc: RequestValidationError) -> JSONResponse:
    errors = exc.errors()
    details = [
        {
            "champ": ".".join(str(item) for item in error["loc"]),
            "code": error["type"],
            "message_fr": "La valeur est absente ou ne respecte pas le type attendu.",
        }
        for error in errors[:20]
    ]
    if len(errors) > len(details):
        details.append({
            "champ": "autres",
            "code": "details_truncated",
            "message_fr": f"{len(errors) - len(details)} erreurs supplémentaires omises.",
        })
    return JSONResponse(
        status_code=422,
        content={
            "error": {
                "code": "invalid_request",
                "message_fr": "La requête ne respecte pas le contrat attendu.",
                "details": details,
            }
        },
    )


@app.exception_handler(ValueError)
async def value_error(_: Request, exc: ValueError) -> JSONResponse:
    logger.info("Rejected invalid scientific input: %s", exc)
    return JSONResponse(
        status_code=422,
        content={
            "error": {
                "code": "invalid_scientific_input",
                "message_fr": "Le calcul a été refusé car une entrée ne respecte pas les contraintes scientifiques.",
                "details": [],
            }
        },
    )


@app.exception_handler(RuntimeError)
async def runtime_error(_: Request, exc: RuntimeError) -> JSONResponse:
    logger.error(
        "Irrigation API runtime failure",
        exc_info=(type(exc), exc, exc.__traceback__),
    )
    return JSONResponse(
        status_code=503,
        content={
            "error": {
                "code": "scientific_service_unavailable",
                "message_fr": "Le moteur scientifique local ou ses dépendances ne sont pas disponibles.",
                "details": [],
            }
        },
    )


@app.exception_handler(FileNotFoundError)
async def file_not_found(_: Request, exc: FileNotFoundError) -> JSONResponse:
    logger.error(
        "Required scientific artifact is unavailable",
        exc_info=(type(exc), exc, exc.__traceback__),
    )
    return JSONResponse(
        status_code=503,
        content={
            "error": {
                "code": "scientific_artifact_unavailable",
                "message_fr": "Un protocole ou artefact scientifique local requis est indisponible.",
                "details": [],
            }
        },
    )


@app.exception_handler(Exception)
async def unexpected_error(_: Request, exc: Exception) -> JSONResponse:
    logger.error(
        "Unexpected irrigation API failure",
        exc_info=(type(exc), exc, exc.__traceback__),
    )
    return JSONResponse(
        status_code=500,
        content={
            "error": {
                "code": "internal_scientific_service_error",
                "message_fr": "Une erreur interne empêche le calcul scientifique.",
                "details": [],
            }
        },
    )


@app.get("/irrigation/health", response_model=HealthResponse, tags=["service"])
def health() -> dict[str, Any]:
    readiness = _operational_status()
    return {
        "status": "healthy",
        "service": "ard-irrigation",
        "schema_version": "a07.v1",
        **readiness,
        "timesfm_loaded": runtime.model_loaded,
    }


@app.get("/irrigation/model-info", response_model=ModelInfoResponse, tags=["service"])
def model_info() -> dict[str, Any]:
    return runtime.model_info()


@app.get("/irrigation/data-status", response_model=DataStatusResponse, tags=["service"])
def data_status() -> dict[str, Any]:
    report = _report()
    return {
        "readiness": _operational_status(),
        "sources": report["sources"],
        "evidence_as_of_utc": report["evidence_as_of_utc"],
        "message_fr": (
            "Cet état décrit le cache global documenté à la date indiquée, pas les entrées d’une parcelle. "
            "Aucune collecte n’est déclenchée par cet endpoint."
        ),
    }


@app.post(
    "/irrigation/forecast",
    response_model=DashboardResponse,
    responses={422: {"model": ApiErrorResponse}, 503: {"model": ApiErrorResponse}},
    tags=["scientific operations"],
)
def forecast(body: CalculationInput) -> dict[str, Any]:
    request = _validate_input(body)
    context = request["context"]
    quality = None
    if _is_operational(request):
        quality = assemble_a07_calculation_request(
            context=context,
            agronomy=request["agronomy"],
            regional_history=request["soil_moisture"],
            regional_history_contract=body.regional_history_contract,
            field_rootzone_measurement=body.field_rootzone_measurement,
            weather_records=request["weather"],
            irrigation_history=request["irrigation_history"],
            irrigation_history_verified=body.irrigation_history_verified,
        )
        if not quality["readiness"]["regional_forecast_ready"]:
            return _operational_abstention("soil_moisture_forecast", context["mode"], body, request)
    snapshot = _snapshot(body, request)
    history = _soil_moisture_history(request["soil_moisture"])
    trace = _soil_moisture_trace(request, body.metadata)
    threshold = _irrigation_threshold_payload({}, snapshot)
    result = runtime.forecast(request["soil_moisture"], context["calculation_at"])
    if result.get("status") == "ABSTAINED":
        return dashboard_contract(
            metadata=_model_metadata(context["mode"], body.metadata.get("synthetic") is True),
            soil_moisture_history=history,
            irrigation_threshold=threshold,
            data_quality={
                **trace,
                "regional_forecast_ready": True,
                "operational_inputs_ready": (
                    quality["readiness"]["operational_recommendation_ready"]
                    if _is_operational(request) else None
                ),
            },
            soil_moisture_forecast=[],
            warnings=result["explanation_fr"],
            limitations=[result["reason_code"]],
        )
    return dashboard_contract(
        metadata=_model_metadata(context["mode"], body.metadata.get("synthetic") is True),
        soil_moisture_history=history,
        irrigation_threshold=threshold,
        data_quality={
            **trace,
            "regional_forecast_ready": True,
            "operational_inputs_ready": (
                quality["readiness"]["operational_recommendation_ready"]
                if _is_operational(request) else None
            ),
        },
        soil_moisture_forecast=result["forecast"],
        model_information={
            key: result[key] for key in (
                "model_id", "model_revision", "protocol_sha256", "context_days",
                "input_fingerprint", "valid_until", "cache_status", "quantile_levels",
            )
        },
        limitations=result["limits"],
    )


@app.post(
    "/irrigation/water-needs",
    response_model=DashboardResponse,
    responses={422: {"model": ApiErrorResponse}, 503: {"model": ApiErrorResponse}},
    tags=["scientific operations"],
)
def water_needs(body: CalculationInput) -> dict[str, Any]:
    request = _validate_input(body)
    context = request["context"]
    if _is_operational(request):
        return _operational_abstention("water_needs_series", context["mode"], body, request)
    snapshot = _snapshot(body, request)
    synthetic = body.metadata.get("synthetic") is True
    result = water_recommendation(snapshot, source="a07.v1 inputs", synthetic=synthetic).to_dict()
    calculation = result["data"]
    return dashboard_contract(
        metadata=_model_metadata(context["mode"], synthetic),
        parcel_context={"parcel_id": context["parcel_id"], "crop_id": context["crop_id"]},
        current_conditions={"rootzone_moisture_m3_m3": snapshot["rootzone_moisture_m3_m3"]},
        evapotranspiration_series=[
            {"date": row["date"], "et0_mm": row.get("et0_mm"), "etc_mm": row.get("etc_mm")}
            for row in calculation.get("water_needs", [])
        ],
        precipitation_series=[
            {"date": row["date"], "precipitation_mm": row.get("precipitation_mm"),
             "effective_rain_mm": row.get("effective_rain_mm")}
            for row in snapshot["weather"]
        ],
        water_needs_series=calculation.get("water_needs", []),
        soil_moisture_history=_soil_moisture_history(request["soil_moisture"]),
        irrigation_threshold=_irrigation_threshold_payload(calculation, snapshot),
        data_quality={
            "complete": not calculation.get("missing_inputs"),
            "missing_input_codes": calculation.get("missing_inputs", []),
            "synthetic": synthetic,
        },
        warnings=calculation.get("explanation_fr", []),
    )


@app.post(
    "/irrigation/recommendation",
    response_model=DashboardResponse,
    responses={422: {"model": ApiErrorResponse}, 503: {"model": ApiErrorResponse}},
    tags=["scientific operations"],
)
def recommendation(body: CalculationInput) -> dict[str, Any]:
    request = _validate_input(body)
    context = request["context"]
    operational = _is_operational(request)
    quality = None
    if operational:
        if body.metadata.get("synthetic") is True:
            return _operational_abstention("recommendation", context["mode"], body, request)
        quality = assemble_a07_calculation_request(
            context=context,
            agronomy=request["agronomy"],
            regional_history=request["soil_moisture"],
            regional_history_contract=body.regional_history_contract,
            field_rootzone_measurement=body.field_rootzone_measurement,
            weather_records=request["weather"],
            irrigation_history=request["irrigation_history"],
            irrigation_history_verified=body.irrigation_history_verified,
        )
        if not quality["readiness"]["operational_recommendation_ready"]:
            return _operational_abstention("recommendation", context["mode"], body, request)
    synthetic = body.metadata.get("synthetic") is True
    snapshot = _jsonable_snapshot(body, request)
    forecast_result = body.forecast
    if forecast_result is None and len(request["soil_moisture"]) == CONTEXT_DAYS:
        forecast_result = runtime.forecast(
            request["soil_moisture"], context["calculation_at"]
        )
        if forecast_result.get("status") == "ABSTAINED":
            forecast_result = None
    result = recommendation_from_snapshot(
        snapshot,
        mode=context["mode"],
        forecast=forecast_result,
        data_quality=(
            {
                "status": "qualified",
                "field_rootzone_status": quality["field_rootzone_status"],
                "field_measurement_scope": "parcel",
                "weather_status": quality["weather_quality"]["status"],
                "freshness_status": "qualified",
            } if operational and quality else
            {"status": "synthetic"} if synthetic else {}
        ),
    )
    if operational and result.get("confidence_status") == "ABSTAINED":
        return _abstention(
            "recommendation",
            result.get("reason_codes", ["operational_inputs_not_qualified"]),
            result.get("explanation_fr", ["Le calcul opérationnel ne dispose pas des données requises."]),
            mode=context["mode"],
            additional_sections={"soil_moisture_history": _soil_moisture_history(request["soil_moisture"])},
        )
    return dashboard_contract(
        metadata=_model_metadata(context["mode"], synthetic),
        soil_moisture_history=_soil_moisture_history(request["soil_moisture"]),
        irrigation_threshold=_irrigation_threshold_payload(
            result.get("calculation") or {},
            snapshot,
        ),
        recommendation=result,
        water_needs_series=(result.get("calculation") or {}).get("water_needs", []),
        warnings=result.get("warnings", []),
        limitations=result.get("assumptions", []),
    )


@app.post(
    "/irrigation/schedule",
    response_model=DashboardResponse,
    responses={422: {"model": ApiErrorResponse}, 503: {"model": ApiErrorResponse}},
    tags=["planning"],
)
def schedule(body: ScheduleInput) -> dict[str, Any]:
    if body.mode == "operational":
        return _operational_abstention("planning_proposal", body.mode)
    proposal = propose_schedule(
        body.recommendation,
        body.available_slots,
        now=body.now,
        constraints=body.constraints,
        desired_window=body.desired_window,
        valid_until=body.valid_until,
    )
    return dashboard_contract(
        metadata=_model_metadata(body.mode, body.synthetic),
        planning_proposal=proposal,
    )


@app.post(
    "/irrigation/recalculate",
    response_model=DashboardResponse,
    responses={422: {"model": ApiErrorResponse}, 503: {"model": ApiErrorResponse}},
    tags=["planning"],
)
def recalculate(body: RecalculationInput) -> dict[str, Any]:
    if body.mode == "operational":
        return _operational_abstention("recalculation", body.mode)
    calculation_at = body.calculation_at
    if calculation_at.utcoffset() != timedelta(0):
        raise ValueError("calculation_at doit utiliser UTC.")
    result = recalculate_snapshot(
        body.previous_snapshot,
        body.current_snapshot,
        body.previous_recommendation,
        existing_plan=body.existing_plan,
        previous_forecast=body.previous_forecast,
        current_moisture_history=body.current_moisture_history,
        calculation_at=calculation_at,
        significance_thresholds=body.significance_thresholds,
        adapter=runtime,
        mode=body.mode,
        data_quality=body.data_quality,
    )
    return dashboard_contract(
        metadata=_model_metadata(body.mode, body.synthetic),
        soil_moisture_history=_soil_moisture_history(body.current_moisture_history),
        recalculation=result,
    )


@app.post(
    "/irrigation/scenarios",
    response_model=DashboardResponse,
    responses={422: {"model": ApiErrorResponse}, 503: {"model": ApiErrorResponse}},
    tags=["scientific operations"],
)
def scenarios(body: ScenariosInput) -> dict[str, Any]:
    request = _validate_input(body.calculation)
    context = request["context"]
    if _is_operational(request):
        return _operational_abstention("scenario_comparison", context["mode"], body.calculation, request)
    synthetic = body.calculation.metadata.get("synthetic") is True
    snapshot = _snapshot(body.calculation, request)
    result = compare_scenarios(
        snapshot,
        body.alternatives,
        mode=context["mode"],
        data_quality={"status": "synthetic"} if synthetic else {},
    )
    return dashboard_contract(
        metadata=_model_metadata(context["mode"], synthetic),
        soil_moisture_history=_soil_moisture_history(request["soil_moisture"]),
        irrigation_threshold=_irrigation_threshold_payload({}, snapshot),
        scenario_comparison=result,
    )


@app.get(
    "/irrigation/demo/{operation}",
    response_model=DashboardResponse,
    tags=["demonstration"],
)
def demonstration(operation: Literal["forecast", "recommendation", "schedule"]) -> dict[str, Any]:
    """Run the bundled synthetic scenario without changing operational inputs."""
    fixture = PROJECT_ROOT / "examples" / "api" / f"{operation}.request.json"
    with fixture.open(encoding="utf-8") as source:
        payload = json.load(source)
    if operation == "forecast":
        for index, observation in enumerate(payload["calculation_request"]["soil_moisture"]):
            observation["soil_moisture_rootzone_m3_m3"] = round(
                0.21 + 0.035 * sin(2 * pi * index / 90)
                + 0.008 * sin(2 * pi * index / 17), 6
            )
            observation["source"] = "synthetic_demonstration"
            observation["quality"] = "synthetic_not_operational"
            observation["provenance"] = "Generated teaching series; not a NASA observation."
    if operation == "schedule":
        result = schedule(ScheduleInput.model_validate(payload))
    else:
        calculation = CalculationInput.model_validate(payload)
        if calculation.metadata.get("synthetic") is not True:
            raise ValueError("The demonstration fixture must be synthetic.")
        result = forecast(calculation) if operation == "forecast" else recommendation(calculation)
    result["metadata"] = {
        **result["metadata"],
        "demonstration": True,
        "scenario_date": "2026-07-01",
        "operationally_validated": False,
        "automatic_actuation_authorized": False,
    }
    return result

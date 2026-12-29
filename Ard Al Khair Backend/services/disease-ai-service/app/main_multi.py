from contextlib import asynccontextmanager
from typing import Optional, Literal

from fastapi import (
    FastAPI,
    File,
    Form,
    UploadFile,
    HTTPException,
    Request
)

from starlette.concurrency import run_in_threadpool

from .model_manager import ModelManager

from .predictor import (
    InvalidImageError,
    MAX_IMAGE_BYTES
)

from .schemas import PredictionResponse
from .request_limit import RequestBodyLimitMiddleware


MAX_REQUEST_BODY_BYTES = MAX_IMAGE_BYTES + 64 * 1024


@asynccontextmanager
async def lifespan(app):

    app.state.manager = ModelManager()

    with app.state.manager.lock:

        app.state.manager.load_experimental(
            "V7.6-E3"
        )

    yield

    app.state.manager = None


app = FastAPI(

    title="ARD AL KHAIR - Disease AI",

    version="1.2.0",

    description=(
        "Classification vegetale supervisee. "
        "V7.6-E3 pour les 14 cultures."
    ),

    lifespan=lifespan
)

app.add_middleware(
    RequestBodyLimitMiddleware,
    max_body_bytes=MAX_REQUEST_BODY_BYTES,
    path="/api/v1/predict"
)


@app.get("/health")
def health(request: Request):

    manager = request.app.state.manager

    return {

        "status": "UP",

        "service": "disease-ai-service",

        "model": "EfficientNetB0-V7.6-E3",

        "model_loaded": True,

        "mode": "supervised",

        **manager.status()
    }


@app.get("/api/v1/model")
def model_info(request: Request):

    manager = request.app.state.manager

    info = manager.registry["models"]["V7.6-E3"]

    from pathlib import Path
    import json

    base = Path(__file__).resolve().parents[1]

    return json.loads(
        (base / info["metadata"])
        .read_text(encoding="utf-8")
    )


@app.get("/api/v1/models")
def models_info(request: Request):

    manager = request.app.state.manager

    return {

        **manager.status(),

        "models": [

            {
                "version": name,
                "role": info["role"],
                "classes": info["classes"],
                "experimental": info["experimental"],
                "metrics": info["metrics"]
            }

            for name, info
            in manager.registry["models"].items()
        ]
    }


@app.get("/api/v1/classes")
def classes(request: Request):

    predictor = (
        request.app.state.manager.predictor
    )

    return {

        "count": len(predictor.classes),

        "cultures": predictor.cultures,

        "classes": predictor.classes
    }


@app.post(
    "/api/v1/predict",
    response_model=PredictionResponse
)
async def predict(

    request: Request,

    image: UploadFile = File(...),

    culture: Optional[str] = Form(
        default=None,
        max_length=100
    ),

    model_version: Literal[
        "V7.6-E3"
    ] = Form(default="V7.6-E3")
):

    try:

        if image.content_type not in {
            "image/jpeg",
            "image/png",
            "image/webp"
        }:

            raise HTTPException(
                status_code=415,
                detail="Format image non accepte"
            )

        raw = await image.read(
            MAX_IMAGE_BYTES + 1
        )

        if len(raw) > MAX_IMAGE_BYTES:

            raise HTTPException(
                status_code=413,
                detail="Image trop volumineuse"
            )

        return await run_in_threadpool(

            request.app.state.manager.predict,

            raw,

            culture,

            model_version
        )

    except InvalidImageError as exc:

        raise HTTPException(
            status_code=422,
            detail=str(exc)
        ) from exc

    finally:

        await image.close()

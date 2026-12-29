from contextlib import asynccontextmanager
from typing import Optional

from fastapi import (
    FastAPI,
    File,
    Form,
    UploadFile,
    HTTPException,
    Request
)

from starlette.concurrency import run_in_threadpool

from .predictor import (
    DiseasePredictor,
    InvalidImageError,
    MAX_IMAGE_BYTES
)

from .schemas import PredictionResponse


@asynccontextmanager
async def lifespan(app):

    app.state.predictor = DiseasePredictor()

    yield

    app.state.predictor = None


app = FastAPI(

    title="ARD AL KHAIR — Disease AI",

    version="1.0.0",

    description=(
        "Service experimental de classification "
        "des maladies vegetales. "
        "Verification humaine obligatoire."
    ),

    lifespan=lifespan
)


@app.get("/health")
def health(request: Request):

    predictor = request.app.state.predictor
    version = predictor.metadata["model_version"] if predictor is not None else None
    model = f"{predictor.metadata['model_name']}-{version}" if predictor is not None else None

    return {

        "status": "UP",

        "service": "disease-ai-service",

        "model": model,

        "model_loaded": predictor is not None,

        "mode": "supervised"
    }


@app.get("/api/v1/model")
def model_info(request: Request):

    return request.app.state.predictor.metadata


@app.get("/api/v1/classes")
def classes(request: Request):

    predictor = request.app.state.predictor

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
    )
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

        predictor = request.app.state.predictor

        return await run_in_threadpool(

            predictor.predict,

            raw,

            culture
        )

    except InvalidImageError as exc:

        raise HTTPException(

            status_code=422,

            detail=str(exc)

        ) from exc

    finally:

        await image.close()

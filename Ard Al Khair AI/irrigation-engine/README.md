# ARD AL KHAIR Irrigation Engine V1

Portable scientific package for TimesFM 2.5 forecasting and FAO-56 irrigation
calculations under the frozen `a07.v1` contract. The package is independent of
the main frontend and Spring Boot service.

## Requirements and launch

Use Python 3.12 and the exact versions in the requirement files. Install the
CPU wheel from the official PyTorch index before resolving the remaining pins:

```powershell
python -m pip install --no-deps -r requirements-torch-cpu.txt
python -m pip install -r requirements-runtime.txt
```

`requirements-torch-cpu.txt` uses
`https://download.pytorch.org/whl/cpu`; `--no-deps` keeps this install to the
pinned CPU wheel, and the runtime lock then
installs the remaining pinned dependencies without substituting a torch build.
These commands were validated in an independent Python 3.12.9 environment.
Set `PYTHONPATH=src` and run:

```powershell
./scripts/run_irrigation_engine.ps1 -BindHost 127.0.0.1 -Port 8000
```

The main repository provisions the unchanged model files under
`assets/timesfm/` and the private frozen protocol under `assets/protocols/`.
Set `ARD_TIMESFM_MODEL_DIR` and `ARD_TIMESFM_PROTOCOL_PATH` to those local
resources; the example values are relative to the backend Compose file.
The model weights and private protocol are provisioned outside Git. The model
configuration is tracked and both directories are mounted read-only. For
deployments outside the source tree, set `ARD_TIMESFM_MODEL_DIR`
to the unchanged model revision directory. `ARD_TIMESFM_PROTOCOL_PATH` and
`ARD_TIMESFM_WEIGHTS_MANIFEST` can override the default references. See
`configs/engine.env.example`.

The adapter verifies the frozen protocol SHA-256 and the model config/weights
SHA-256 before loading. The frozen protocol, model weights (925,181,104 bytes),
and external/raw data are deliberately not in either archive; see
`ASSETS_MANIFEST.json`.

Download `model.safetensors` from the
[pinned TimesFM revision](https://huggingface.co/google/timesfm-2.5-200m-pytorch/tree/1d952420fba87f3c6dee4f240de0f1a0fbc790e3).
Place it beside `assets/timesfm/config.json`, or point `ARD_TIMESFM_MODEL_DIR`
at a directory containing both files. Compare the downloaded file's SHA-256
with `ASSETS_MANIFEST.json` before launch. Obtain the private protocol from the
project maintainers and provision it unchanged at `ARD_TIMESFM_PROTOCOL_PATH`.
The frozen protocol contains legacy absolute personal paths in its
`model_directory`, `source_reports`, and `protected_files` metadata. They are
preserved unchanged to retain the protocol SHA-256; the adapter resolves model
weights from `ARD_TIMESFM_MODEL_DIR` instead. Keep the protocol local; its
portable relative path and checksum are recorded in
`configs/timesfm_provisioning.manifest.json`.

## Docker CPU deployment

The Linux image uses the pinned Python 3.12 runtime, one Uvicorn worker, and
listens on container port 8001. FastAPI is only attached to the internal
`backend` network; no host port is published. Copy `.env.example` to `.env`,
set both external asset paths, then run from the repository root:

```powershell
docker compose --env-file "Ard Al Khair AI/irrigation-engine/.env" up --build -d irrigation-engine
```

The model directory and frozen protocol are mounted read-only and are not copied
into the image. Do not push an image containing local evidence or credentials.
The model checksum manifest is `configs/timesfm_weights_manifest.json`; the
local frozen protocol must match the SHA-256 in
`configs/timesfm_provisioning.manifest.json`.

## RabbitMQ worker

When `ARD_AMQP_ENABLED=true`, FastAPI starts one Pika consumer thread in the same
Uvicorn process. It dispatches the six existing API operations and shares their
singleton TimesFM runtime. Requests and results use durable JSON messages on
the `irrigation.engine` topic exchange; retries are bounded, expired/invalid
messages go to the DLQ, and request results are deduplicated in the persistent
SQLite volume. ACK follows a publisher-confirmed result, retry, or DLQ
transfer. An `ABSTAINED` scientific response is a successful result.

See the versioned contracts under `Ard Al Khair Backend/contracts/asyncapi/`
and `Ard Al Khair Backend/contracts/json-schema/`.

## API and verification

OpenAPI: `docs/integration/irrigation-openapi.json`. Nine API operations are
exposed under `/irrigation/`; examples are in `examples/api/`. Run software
tests with:

```powershell
$env:PYTHONPATH = 'src'
python -m unittest discover -s tests -v
```

`scripts/validate_irrigation_engine.py --verify-weights` checks the frozen
protocol, imports, OpenAPI operation set, and local model assets.

## Scientific and operational limits

TimesFM 2.5 remains zero-shot, CPU-only, with 231,289,280 parameters, a 512-day
input context and 24/48/72-hour horizons. SMAP is regional and is never
substituted for parcel root-zone measurements. The FAO-56 calculations do not
authorize actuation. As of the cited data audit, there are 0/512 qualified
consecutive daily SMAP observations and no trusted Open-Meteo issue timestamp;
operational use therefore abstains. Software, scientific, deployment and
agricultural validation are distinct and are not interchangeable.

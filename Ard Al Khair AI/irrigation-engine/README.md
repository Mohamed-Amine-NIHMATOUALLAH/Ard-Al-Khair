# ARD AL KHAIR Irrigation Engine V1

Portable scientific package for TimesFM 2.5 forecasting and FAO-56 irrigation
calculations under the frozen `a07.v1` contract. The package is independent of
the main frontend and Spring Boot service.

## Install and verify the assets

Run these commands from the repository root with Python 3.12. Obtain the
original frozen protocol from a maintainer through a private channel.

Windows PowerShell:

```powershell
$engine = 'Ard Al Khair AI/irrigation-engine'
python "$engine/scripts/setup_irrigation_assets.py" --protocol 'C:/path/to/protocol.json'
python "$engine/scripts/setup_irrigation_assets.py" --check
Copy-Item 'Ard Al Khair Backend/.env.example' 'Ard Al Khair Backend/.env'
```

macOS or Linux:

```bash
engine='Ard Al Khair AI/irrigation-engine'
python3 "$engine/scripts/setup_irrigation_assets.py" --protocol '/path/to/protocol.json'
python3 "$engine/scripts/setup_irrigation_assets.py" --check
cp 'Ard Al Khair Backend/.env.example' 'Ard Al Khair Backend/.env'
```

The installer verifies the protocol, configuration and weights against
`ASSETS_MANIFEST.json` and `configs/timesfm_weights_manifest.json`. It copies the
protocol byte-for-byte to `assets/protocols/protocol.json` and downloads missing
model files from the [pinned TimesFM revision](https://huggingface.co/google/timesfm-2.5-200m-pytorch/tree/1d952420fba87f3c6dee4f240de0f1a0fbc790e3).
Allow about 1 GB of free disk space. Subsequent runs reuse verified files.
`--check` works offline and exits nonzero if any required asset fails.
The protocol contains legacy personal paths and stays outside Git. The adapter
uses the configured path to the local model instead of those historic paths.

## Docker CPU deployment

Set local passwords in `Ard Al Khair Backend/.env` before starting Compose.
Use the same PostgreSQL and RabbitMQ credentials as any existing volumes for
this project. Fresh RabbitMQ volumes initialize their user and vhost from
`RABBITMQ_DEFAULT_USER`, `RABBITMQ_DEFAULT_PASS` and `RABBITMQ_DEFAULT_VHOST`.

Install JDK 21 and Maven 3.9. From the repository root, package the Java
service before building its Docker image. These commands work in PowerShell,
macOS and Linux:

```sh
mvn -f "Ard Al Khair Backend/services/irrigation-service/pom.xml" package
docker compose --profile irrigation config --quiet
docker compose --profile irrigation up -d --build rabbitmq postgres irrigation-engine irrigation-service
docker compose --profile irrigation ps
curl http://127.0.0.1:8084/actuator/health
docker compose exec irrigation-engine python -c "import urllib.request; [print(p, urllib.request.urlopen('http://localhost:8001/irrigation/'+p).read().decode()) for p in ('health','model-info','data-status')]"
```

PostgreSQL creates the irrigation database and role when initializing a fresh
volume. If this deployment reuses a volume created before the irrigation
database was added, run these commands from the repository root:

```sh
docker compose up -d --wait postgres
docker compose exec -T postgres psql -U postgres -d postgres -f /docker-entrypoint-initdb.d/20-create-irrigation-database.sql
docker compose --profile irrigation up -d irrigation-service
```

Use `curl.exe` on Windows if PowerShell resolves `curl` to an alias. The engine
exposes port 8001 inside the Compose network. Requests to protected Java endpoints
also need the project identity and parcel services and a valid token.

Compose mounts the model directory and the protocol read-only and uses the
`rabbitmq` service DNS name for both irrigation components. The optional
`ARD_TIMESFM_MODEL_DIR` and `ARD_TIMESFM_PROTOCOL_PATH` overrides in the backend
`.env` refer to host paths relative to `Ard Al Khair Backend/compose.yml` or to
absolute host paths. Leave them unset to use the installer's directories.

For a native Python run, install the pinned runtime dependencies from the
engine directory. Use the same Python 3.12 interpreter for both commands and
the server. The CPU wheel pins target Linux and Windows. The Docker route
provides the pinned Linux runtime on supported macOS hosts.

```sh
python -m pip install --no-deps -r requirements-torch-cpu.txt
python -m pip install -r requirements-runtime.txt
```

PowerShell:

```powershell
$env:PYTHONPATH = 'src'
$env:ARD_TIMESFM_MODEL_DIR = 'assets/timesfm'
$env:ARD_TIMESFM_PROTOCOL_PATH = 'assets/protocols/protocol.json'
python -m uvicorn ard_irrigation.api:app --host 127.0.0.1 --port 8001
```

macOS or Linux:

```bash
PYTHONPATH=src ARD_TIMESFM_MODEL_DIR=assets/timesfm ARD_TIMESFM_PROTOCOL_PATH=assets/protocols/protocol.json python3 -m uvicorn ard_irrigation.api:app --host 127.0.0.1 --port 8001
```

If Compose reports a missing bind source, run the installer and check the
backend `.env` overrides. If the installer reports a size or SHA-256 mismatch,
move the invalid file aside and rerun the installer with the original protocol
if needed. If AMQP reports an authentication error, check that the RabbitMQ
user has access to the configured vhost and that credentials match those
initialized in the broker volume. Inspect service logs with
`docker compose --profile irrigation logs irrigation-engine irrigation-service rabbitmq`.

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

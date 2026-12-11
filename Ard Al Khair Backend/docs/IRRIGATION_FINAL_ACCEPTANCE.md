# Irrigation final acceptance

Date: 2026-12-10  
Verdict: **PARTIAL — direct test-fixture Java → AMQP → Python → PostgreSQL → HTTP
acceptance passed; live Keycloak and Parcel Service acceptance remains pending.**

## Final direct Java–Python acceptance update

- PASS: JDK 21 `clean verify` completed with Maven Enforcer enabled; 6 tests
  passed, including a focused Outbox transaction regression test.
- PASS: the service image was rebuilt as
  `sha256:968dc286c950e0c7ff6fb0f4f74bbe33f84b57382a329c234986d4ca755d1223`
  (168,101,079 bytes); the recreated service is healthy.
- PASS: Java and the recreated engine use `ard-al-khair-full-rabbitmq-1`,
  vhost `/ard-irrigation`; both are connected to that broker.
- PASS: a temporary RS256 test identity and parcel-ownership fixture exercised
  the real authenticated HTTP submission path; production security was not
  disabled, and the fixture was removed afterward.
- PASS: six unique Java HTTP submissions traversed the Outbox, RabbitMQ,
  Python worker, result queue and Java persistence: RECOMMENDATION, FORECAST,
  WATER_NEEDS, SCHEDULE, RECALCULATE and SCENARIOS. All six returned COMPLETED
  with matching correlation IDs and complete results readable from PostgreSQL.
- PASS: all six Outbox rows have `published_at`, zero attempts and no failure.
  The prior self-invocation bypass of `@Transactional` was fixed by dispatching
  each event inside a `TransactionTemplate`.
- PASS: fixture forecast used 512 observations and horizons 24/48/72;
  FAO-56 values were 47.1 mm net, 55.4118 mm gross, 66.4941 m³ and
  221.6471 minutes. Schedule output retained human confirmation.
- NOTE: the two preserved engine containers currently create two consumers on
  `irrigation.engine.requests`. No container, volume or queue was purged.
  `irrigation.service.results` ended at 134 ready messages with no consumer;
  quarantine and DLQ queues were left intact.
- PENDING: production Keycloak/Parcel ownership and cross-user tests were not
  run; only the isolated test fixture was used.

Statuses below describe evidence available at this handoff. A passing build or
healthy process is not treated as proof of end-to-end business behavior.

## 1. Paths and scientific assets

| Item | Status | Evidence |
| --- | --- | --- |
| Engine source | PASS | Present under `Ard Al Khair AI/irrigation-engine`; source transfer and prior 70-test validation are existing evidence. |
| TimesFM weights | PASS | Local `assets/timesfm/model.safetensors`, 925,181,104 bytes; SHA-256 `2f776efe6245e42b24bc4153ffdf61810140210e4bd3b01fb21f7aa779ab6ce8`. |
| TimesFM config | PASS | Local `assets/timesfm/config.json`, 475 bytes; SHA-256 `cd3315b760d5cc7e278d7afdf41b897031ced888fc6c115bd9b3ac0ea2c47408`. |
| Frozen protocol | PASS | Local `assets/protocols/protocol.json`, 491,436 bytes; SHA-256 `dc3a69d6f427a637653a64bc4f49228bfd33eaa6a3997a713bce4a3a795c6533`. Protocol bytes were copied unchanged. |
| Disk / provisioning | PASS | Before copy, 43,687,444,480 bytes were free. Only the two required model files and protocol were copied; no downloads or dataset copies. |
| Git/build-context exclusion | PASS | Exact asset directories are ignored by root `.gitignore` and engine `.dockerignore`; `git check-ignore` confirmed all three files. |
| Portable Compose paths | PASS | Compose config resolves model and protocol bind sources to the local asset files; both mounts are read-only. |
| Engine imports / resource verification from local assets | PASS | One-off run of the existing engine image with `--network none` and local read-only mounts: 21 package modules imported, 9 API paths found, weight/config/protocol verified, 231,289,280 parameters, 512-day context, horizons 24/48/72. |
| Inference after local rebind | PASS | Recreated local engine uses the provisioned local read-only assets; the direct Java→worker forecast completed with 512 observations and 24/48/72 h horizons. |
| Runtime independence from original directory | PASS for the tested container path | The recreated engine resolved the local assets and served the direct request without requiring a new download. |

The frozen protocol contains legacy personal-path metadata; its contents were
not edited or published. The original source directory was not removed.

## 2. Java structure and build

- Microservice path: `Ard Al Khair Backend/services/irrigation-service`.
- **62** Java source files, **9** JPA entity classes, **2** Flyway migrations.
- Existing layers include clients, config, DTOs, entities, enums, exceptions,
  mappers, repositories, REST controllers, scheduler, services, validation,
  messaging, security and outbox.
- The final JDK 21 / Maven Enforcer `clean verify` completed successfully for
  the irrigation module: **6 tests passed, 0 failed, 0 errors**.
- The related clean verification of irrigation, Gateway and Config Server
  completed successfully: **31 tests passed, 0 failed, 0 errors**. Gateway
  routing/security coverage included the irrigation route.
- No Java source changes were made during the asset-provisioning phase; these
  prior results remain applicable.
- Dockerfile and README are present. The final Java image is
  `ard-al-khair-local-irrigation-service:latest`, image ID
  `sha256:968dc286c950e0c7ff6fb0f4f74bbe33f84b57382a329c234986d4ca755d1223`,
  size **168,101,079 bytes**; the active service was recreated from this image
  and is healthy.

## 3. REST surface and frontend mapping

OpenAPI 3.1 was read from the running service. It contains 12 path templates
and 14 method/path operations:

- `POST /api/v1/irrigation/calculations`
- `GET /api/v1/irrigation/calculations/{taskId}`
- `GET /api/v1/irrigation/parcels/{parcelId}/dashboard`
- `GET/POST /api/v1/irrigation/parcels/{parcelId}/executions`
- `GET /api/v1/irrigation/parcels/{parcelId}/plans`
- `GET /api/v1/irrigation/parcels/{parcelId}/recalculation/history`
- `GET/PUT /api/v1/irrigation/parcels/{parcelId}/recalculation/settings`
- `GET /api/v1/irrigation/parcels/{parcelId}/recommendations`
- `POST /api/v1/irrigation/plans`
- `POST /api/v1/irrigation/plans/{planId}/confirm`
- `POST /api/v1/irrigation/plans/{planId}/reject`
- `POST /api/v1/irrigation/plans/{planId}/cancel`

The six engine operations are submitted through the calculation endpoint.
`result` is retained as complete JSON; the database does not flatten scientific
fields. The A07 result contract names series for current conditions,
soil-moisture history/forecast, evapotranspiration, precipitation, water needs,
threshold, recommendation, planning proposal, recalculation, scenario
comparison, model information, data quality, warnings and limitations.

The frontend mapping is in `docs/IRRIGATION_FRONTEND_API_MAPPING.md`. Angular
contains irrigation, recalculation, forecast, planning and execution-history
screens, but those screens currently render fixed examples; their common
buttons/forms update local demo state and there is no irrigation API client.
**Angular connection without frontend work: FAIL.** Main supported workflows
have endpoints, but UI wiring is still required. Weather synchronization,
verified farm/crop context, and a typed field-by-field unit/quantile contract
remain unavailable. Plan cancellation has a backend endpoint but is not yet
wired in Angular. A seven-day graph must not be padded with synthetic forecast
values.

## 4. Business coverage matrix

| Functionality | Java / API | Scientific fields or source | Test / status |
| --- | --- | --- | --- |
| Parcel access / caller identity | Submission/query/plan/execution services; JWT `sub`; Parcel client | Parcel ownership call | **PARTIAL** — authenticated HTTP-to-result path passed with a temporary isolated JWT/parcel fixture; production Keycloak, Parcel Service and cross-user ownership were not tested. |
| Farm/crop/area/soil/agronomic context | Calculation DTO + A07 payload validation | A07 accepts crop, soil, capacity, wilting point, root depth, coefficients, area, irrigation method/efficiency/flow, provenance | **BLOCKED** — no available upstream contract verifies farm/crop/soil/area associations; values must not be fabricated. |
| Dashboard / moisture / history / threshold | Dashboard endpoint and complete `DashboardResponse` JSON | `current_conditions`, history, threshold, quality and provenance | **NOT_TESTED** with a qualified parcel dataset; endpoint returns no invented defaults. |
| 24/48/72 h forecast and Q10/Q50/Q90 | `FORECAST`; complete JSON result persisted | Forecast series retained; nested schema permits extensions | **PASS for 512-observation context and 24/48/72 h horizons** through the isolated Java→worker fixture. Q10/Q50/Q90 fields were not asserted individually. |
| ET0/ETc, rainfall, water need, deficit | `FORECAST` / `WATER_NEEDS`; complete result | ET, precipitation, water-needs series and current-condition nodes | **PASS for direct result persistence** using the synthetic fixture; no live weather source was exercised. |
| Recommendation, doses, volume, duration, explanation | `RECOMMENDATION`; full scientific JSON | Recommendation/provenance/warnings preserved without reimplementation | **PASS** through Java round-trip with the reference fixture. |
| Reference fixture values only | Same complete recommendation JSON | Net 47.1 mm; gross 55.4118 mm; 554.1176 m³/ha; 66.4941 m³ total; 221.6471 minutes | **PASS** through Java round-trip. These are fixture expectations, not general recommendations or live farm data. |
| Scientific abstention | Scientific outcome stored as `ABSTAINED`; plan creation rejects abstained jobs | A07 warnings/limitations retained | **NOT_TESTED** through the six final Java requests; Python acceptance previously exercised operational abstention. |
| Plan proposal/list/confirm/reject/revise | Plan endpoints and history entity | Proposal retained as JSON; revisions use `revisesPlanId` | **PARTIAL** — `SCHEDULE` returned a persisted proposal with human confirmation required; plan lifecycle was not exercised. |
| Plan state transitions / no actuation | `PROPOSED` → `CONFIRMED`/`REJECTED`; revision may supersede an unexecuted confirmed plan | Explicit user decision and execution guard | **NOT_TESTED** with persisted user workflows; no physical irrigation action is called. |
| Plan cancellation / standalone manual plan | `POST /api/v1/irrigation/plans/{planId}/cancel`; cancellation applies to eligible unexecuted plans | Explicit user decision and persisted `CANCELLED` state | Endpoint and guard are implemented; a persisted cancellation workflow was not part of the six-operation reception. Standalone manual plans remain unavailable. |
| Calendar month/week | Paginated plan list; dates/slots on plan response | Client can arrange existing plans by period | **PARTIAL** — no server calendar/availability API; creation requires a scientific proposal. |
| Actual irrigation record/history | Execution POST/GET | Net/gross dose mm, volume m³, duration minutes, method, timestamps | **NOT_TESTED** against a real authenticated parcel. No physical actuation. |
| Manual recalculation | `RECALCULATE` operation and recalculation history | Snapshots, previous recommendation and thresholds from caller | **PASS** — fixture result persisted through the direct Java→worker path; automatic scheduling was not tested. |
| Automatic 6/12/24 h settings | Persistent settings and scheduler | Due settings are logged as `SKIPPED_NO_VERIFIED_INPUT` | **PARTIAL** — configuration/history work; automatic calculation is intentionally blocked without fresh trusted inputs. |
| Reuse valid result / prevent duplicate recalculation | Request idempotency and processed-message digest | Same idempotency key compared against request context/payload | **NOT_TESTED** under concurrent/retry workload. |
| Notifications on significant changes | None | No notification provider integration | **FAIL** — not implemented. |
| Scenarios | `SCENARIOS` operation and scenario input schema | `scenario_comparison` retained in result JSON | **PASS** — the three named alternatives were persisted in the direct fixture result. |
| Traceability/history | Calculation, recommendation, plan, plan history, execution, recalculation history, outbox, processed-message entities | Task/correlation/status/time and full result retained | **PARTIAL** — six fixture calculation records and matching correlations persisted; no production workflow data was created. |

Operational recalculation remains guarded. No missing weather, sensor,
ownership or agronomy value was replaced by a demonstration value.

## 5. RabbitMQ, PostgreSQL and security acceptance

| Check | Status | Evidence |
| --- | --- | --- |
| Broker / engine / Java / PostgreSQL health | PASS | RabbitMQ, both Python engines, Java service and PostgreSQL are healthy. Java and the local engine connect to `ard-al-khair-full-rabbitmq-1`, vhost `/ard-irrigation`. |
| Flyway | PASS | Service is healthy on the existing schema; no `repair`, reset or migration was performed in this final verification. |
| Result routing and queue preservation | PASS with backlog noted | Direct requests/results completed through the engine request/result routes. `irrigation.service.results` has no consumer and retains historical messages; no queue was purged. |
| Publisher confirms, Outbox state and result ACK | PASS for six direct requests | Each of the six Outbox rows has a published timestamp, zero retry attempts and no failure; each correlated result was persisted and returned by the authenticated status endpoint. |
| Idempotency context comparison | PASS in code and unit test | Farm/crop are included in the reused-key conflict check; matching replay returns the original job. |
| Full Java request → worker → persisted result | PASS with isolated fixtures | Six unique authenticated HTTP submissions traversed Java Outbox → shared RabbitMQ → Python → RabbitMQ → Java → PostgreSQL; all six results were COMPLETED, correlated and persisted. |
| Active workers and queues | NOTE | Two engine containers consume `irrigation.engine.requests` (consumer count 2); both remain active. At final inspection: requests 0 ready, retry 0, engine results 0, engine DLQ 0, service.engine.dlq 0, quarantine 37, and `irrigation.service.results` 134 ready / 0 consumers. All were preserved. |
| Keycloak effective realm / audience | BLOCKED | Audience mapper is present in the realm import JSON, but the existing Keycloak container is stopped. The realm was not reset or updated through Admin API. |
| Gateway / Config Server / Eureka runtime | BLOCKED | Configuration and Gateway route exist and tests passed, but those containers are stopped. |
| Parcel and sensor source integration | BLOCKED | No running Parcel Service container; no qualified sensor/weather provider was available for acceptance. |
| Anonymous HTTP guard | PASS | Live API request without bearer returned 401. |
| Cross-user authorization | NOT_TESTED | Code scopes persisted records by JWT subject and rechecks parcel access, but no two-user authenticated integration test was possible. |

The six successful fixture tasks were created through the HTTP API, not direct
database insertion. The earlier attempts made before the Outbox transaction fix
expired and remain represented as failed Outbox events. Historical queue
messages and persistent volumes were not deleted.

## 6. Docker state and container replacement

Compose configuration with the `irrigation` profile resolves Java and the
local engine to the same external RabbitMQ network and vhost. The Java service
runs the rebuilt image and is healthy; the local engine is healthy with the
local model/protocol mounts. The pre-existing full engine also remains active,
so two workers consume the shared request queue. Only irrigation-service and
irrigation-engine were recreated; no other services, volumes or queues were
altered.

Current runtime status:

- Healthy: RabbitMQ, Python engine, PostgreSQL, irrigation-service.
- Stopped: Keycloak, Config Server, Eureka, API Gateway.
- Missing/stopped: Parcel Service runtime.

## 7. Portable local provisioning and commands

Provisioning information, if needed on another machine, is in
`Ard Al Khair AI/irrigation-engine/configs/timesfm_provisioning.manifest.json`.
Keep weights and the frozen protocol local, read-only at runtime, out of Git
and images; do not edit the protocol.

```powershell
$engine = 'Ard Al Khair AI\irrigation-engine'
$source = '<local TimesFM snapshot directory>'
New-Item -ItemType Directory -Force -Path "$engine\assets\timesfm", "$engine\assets\protocols" | Out-Null
foreach ($destination in @(
  "$engine\assets\timesfm\model.safetensors",
  "$engine\assets\timesfm\config.json",
  "$engine\assets\protocols\protocol.json"
)) {
  if (Test-Path -LiteralPath $destination) { throw "Refusing to overwrite $destination" }
}
Copy-Item "$source\model.safetensors" "$engine\assets\timesfm\model.safetensors"
Copy-Item "$source\config.json" "$engine\assets\timesfm\config.json"
Copy-Item '<locally provisioned frozen protocol>' "$engine\assets\protocols\protocol.json"
Get-FileHash "$engine\assets\timesfm\model.safetensors" -Algorithm SHA256
Get-FileHash "$engine\assets\timesfm\config.json" -Algorithm SHA256
Get-FileHash "$engine\assets\protocols\protocol.json" -Algorithm SHA256
```

The engine `.env` supplies the local read-only model/protocol paths and shared
RabbitMQ credentials. Secret values are not included here.

Java verification:

```powershell
$env:JAVA_HOME = 'C:\Program Files\OpenJDK\jdk-21.0.11.10-hotspot'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn -f "Ard Al Khair Backend\pom.xml" -pl services\irrigation-service -am clean verify
```

From the repository root, start only the two irrigation containers using the
existing images, env files and shared broker. This does not start or recreate
other services:

```powershell
$compose = @(
  '--env-file', 'Ard Al Khair Backend\.env',
  '--env-file', 'Ard Al Khair AI\irrigation-engine\.env',
  '-f', 'Ard Al Khair Backend\compose.yml',
  '--profile', 'irrigation'
)
docker compose @compose up -d --no-deps irrigation-engine irrigation-service
```

Build Java locally when its source changes, then start with the command above:

```powershell
$env:JAVA_HOME = 'C:\Program Files\OpenJDK\jdk-21.0.11.10-hotspot'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn -f "Ard Al Khair Backend\pom.xml" -pl services\irrigation-service -am clean verify
docker compose @compose build irrigation-service
docker compose @compose up -d --no-deps irrigation-engine irrigation-service
```

## 8. Final internal reception verdict

**INTERNAL DIRECT-PATH ACCEPTANCE: PASS** — all six scientific operations
completed through Java Outbox, the shared RabbitMQ broker, Python worker and
Java/PostgreSQL persistence with matching correlation IDs. The 512-observation
forecast and reference FAO-56 values were preserved. This does not certify
production acceptance: live Keycloak/Parcel ownership and cross-user security,
Gateway/Config Server/Eureka availability, trusted weather/sensor/agronomy
providers, full plan lifecycle, automatic recalculation and Angular API wiring
remain external or untested work. Neither scientific code nor weights/datasets/
protocol were modified; no commit, push, reset or queue purge was performed.

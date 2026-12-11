# Irrigation frontend/API mapping

Status: backend/API mapping only. Angular was inspected but not changed. The
current irrigation screens are demonstrations: their buttons update local
`DemoState`, their charts/tables contain sample values, and no irrigation
`HttpClient` service calls these endpoints.

Direct backend reception: all six operations (`RECOMMENDATION`, `FORECAST`,
`WATER_NEEDS`, `SCHEDULE`, `RECALCULATE`, `SCENARIOS`) completed through
Java HTTP → transactional Outbox → shared RabbitMQ → Python worker → RabbitMQ
→ Java → PostgreSQL using isolated synthetic test inputs. Results were
retrievable by task ID with matching correlation IDs. The forecast used 512
observations and horizons 24/48/72; reference-fixture FAO-56 values were
preserved. This verifies the backend contract path, not live agricultural data
or production identity/parcel integrations.

The relevant screen definitions are in
`../Ard Al Khair frontend/src/app/screen/irrigation-data.ts`; their reusable
rendering and demo actions are in
`../Ard Al Khair frontend/src/app/screen/screen.component.ts` and
`../Ard Al Khair frontend/src/app/screen/screen.component.html`.

## Shared calculation contract

Submit to `POST /api/v1/irrigation/calculations`:

```json
{
  "operation": "FORECAST",
  "parcelId": "<authorized parcel UUID>",
  "farmId": "<verified farm identifier>",
  "cropId": "<verified crop identifier>",
  "payload": {
    "calculation_request": {
      "schema_version": "a07.v1",
      "context": {},
      "agronomy": {},
      "soil_moisture": [],
      "weather": [],
      "irrigation_history": []
    }
  }
}
```

The example shows the envelope shape, not valid agricultural data: the A07
context requires real request/farm/parcel/crop identifiers, coordinates,
timezone, timestamps and mode. Agronomy and source records must come from
verified services or user-entered and provenance-labelled data. Never populate
them from the current demo fixtures.

Optional headers: UUID `Idempotency-Key` and `X-Correlation-ID`. The 202
response contains `taskId`, `correlationId`, `contractVersion`, `status`,
`expiresAt`, and `statusUrl`. Poll `GET /api/v1/irrigation/calculations/{taskId}`
until terminal. The response preserves the complete result in `result`, plus
status, scientific outcome, errors and timestamps. `ABSTAINED` is a valid
scientific outcome; show its reason/warnings and do not render it as a numeric
recommendation.

The result schema exposes the complete `DashboardResponse`: current
conditions, soil-moisture history and forecast, evapotranspiration,
precipitation, water-needs series, threshold, recommendation, planning proposal,
recalculation, scenario comparison, model information, data quality, warnings
and limitations. These nested fields are extensible JSON, not individually
typed Java DTOs. Read units from the actual A07 field contract and display
provenance/quality with the value; do not infer units from translated labels.

## DTOs, units, asynchronous state and errors

| API | Request DTO / parameters | Response DTO and fields | Units / asynchronous behavior |
| --- | --- | --- | --- |
| POST calculations | `CreateCalculationRequest`: `operation`, `parcelId`, `farmId`, `cropId`, operation-specific `payload`, optional `expiresAt`; optional UUID `Idempotency-Key`, optional `X-Correlation-ID` | `CalculationAcceptedResponse`: task/correlation IDs, `contractVersion`, initial status, expiry and `statusUrl` | HTTP 202. Poll status; status is `QUEUED`, `PUBLISHED`, then `COMPLETED`, `FAILED` or `EXPIRED`. `ABSTAINED` is a scientific outcome, not a transport failure. |
| GET calculation status | `taskId` path UUID | `CalculationStatusResponse`: identity, operation/status/outcome, correlation, errors, lifecycle timestamps and full `result` JSON | Full response is stored; use `completedAt` and status rather than inventing a completion time. |
| GET dashboard | `parcelId` path UUID | `IrrigationDashboardResponse`: schema version, parcel/farm/crop, `scientificResult`, pending tasks, `dataAvailability` | Availability is `NO_SCIENTIFIC_RESULT`, `SCIENTIFIC_ABSTENTION`, or `SCIENTIFIC_RESULT_AVAILABLE`; absence is not zero. |
| GET recommendations / plans / executions / recalculation history | `parcelId`; pageable `page`/`size` (server bounds page size to 100) | Spring `Page` of the corresponding status, plan, execution or history DTO | Sort is newest first. Client-side month/week display can filter returned records; do not label an incomplete page as the complete history. |
| POST plan | `CreatePlanRequest`: `calculationJobId`, optional `revisesPlanId`, optional `scheduledStart`/`scheduledEnd`, optional reason | `IrrigationPlanResponse`: ID, parcel/recommendation, revision, status, complete scientific proposal, slot, decisions and version | Slot is an `Instant` interval. Only completed, non-abstained jobs with a human-confirmation proposal qualify. |
| POST execution | `RecordExecutionRequest`: optional `planId`, `executedAt`, `netDoseMm`, `grossDoseMm`, `volumeM3`, `durationMinutes`, `method`, optional notes | `IrrigationExecutionResponse`: saved values and actor/timestamps | Explicit units: mm, m³, minutes. Recording does not actuate irrigation. |
| GET/PUT recalculation settings | `parcelId`; PUT body `{enabled, intervalHours}` | `RecalculationSettingsResponse`: enabled, interval, next due time, automation status and version | Allowed interval: 6, 12 or 24 hours. Current due-state may be `WAITING_FOR_VERIFIED_INPUTS`; do not present it as a completed recalculation. |

Input-unit names in the A07 schema include root-zone moisture `m3/m3`,
`area_ha`, `root_depth_m`, irrigation `flow_rate_m3_h`, weather temperature
`temperature_c`, humidity `relative_humidity_pct`, wind `wind_speed_m_s`,
solar radiation `solar_radiation_mj_m2`, precipitation and reference ET in mm.
Execution units are explicit in their DTO. The nested response JSON remains
the scientific authority for its own per-field units and quantile metadata.
Where a field/unit/quantile is not present in the actual result, the UI must
show it as unavailable instead of deriving or fabricating it.

Expected HTTP handling: 400 for malformed/invalid payloads, 401 for missing or
invalid JWT, 403 for denied parcel ownership, 404 for inaccessible/missing
records, 409 for conflicting idempotency/state transitions, and 503 when the
Parcel Service is unavailable. Render the `ProblemDetail` message safely;
never transform a 503, timeout, or scientific abstention into a successful
numeric value.

## Screen-to-endpoint matrix

| Screen / element | User action or display | API mapping and fields | Status / caveat |
| --- | --- | --- | --- |
| `irrigation` — soil-moisture chart, threshold, ET0, rain, KPIs | Display latest conditions and series | `GET /api/v1/irrigation/parcels/{parcelId}/dashboard`; use `scientificResult.current_conditions`, `soil_moisture_history`, `soil_moisture_forecast`, `evapotranspiration_series`, `precipitation_series`, `irrigation_threshold`, `water_needs_series`, `data_quality` | Available only when a real result exists. No value should be substituted when arrays/fields are absent. |
| `irrigation` — “Calculer la recommandation” | Request recommendation | POST calculation with `operation=RECOMMENDATION`; poll `statusUrl`; read `result.recommendation`, `planning_proposal`, warnings and limitations | Endpoint exists. UI action currently changes demo status only. |
| `recalcul` — “Recalculer maintenant” | Manual recalculation | POST calculation with `operation=RECALCULATE`; required a07.v1 previous/current snapshots, previous recommendation, calculation time, significance thresholds and mode | Endpoint/contract exist; valid snapshots and data provider must be supplied. |
| `recalcul` — “Calculer la recommandation” | New recommendation | POST calculation with `operation=RECOMMENDATION` | Endpoint exists; Angular currently uses demo data. |
| `recalcul` — automatic toggle and 6/12/24 h choices | Configure schedule | `GET`/`PUT /api/v1/irrigation/parcels/{parcelId}/recalculation/settings`; request `{ "enabled": boolean, "intervalHours": 6 \| 12 \| 24 }`; response includes `nextDueAt`, `automationStatus`, `version` | Settings persist. Due runs are skipped as `WAITING_FOR_VERIFIED_INPUTS` until verified fresh input exists; no automatic scientific recalculation is currently claimed. |
| `recalcul` — recalculation history | List attempts | `GET /api/v1/irrigation/parcels/{parcelId}/recalculation/history`; status, reason, previous recommendation/job IDs and timestamp | Endpoint exists; the direct `RECALCULATE` fixture operation passed, but no production user history was exercised. |
| `previsions-irrigation` — forecast chart | Forecast 24/48/72 h and water needs | POST `operation=FORECAST` and/or `WATER_NEEDS`; poll task; read the full forecast and water-needs series, quantiles, horizon and provenance from the result | Java round-trip passed for the 512-observation fixture and 24/48/72 h horizons. Nested quantile/unit fields are not individually typed; render only fields actually returned. The seven-day UI range must not be filled with fabricated forecast points. |
| `previsions-irrigation` — “Recalculer maintenant” | Re-run forecast/needs | POST `FORECAST` or `WATER_NEEDS` according to the requested view | Button is currently a demo action; no automatic weather retrieval endpoint exists. |
| `planification` — AI proposal | Produce scheduling proposal | POST `operation=SCHEDULE` with recommendation, available slots, `now`, constraints and mode; poll result and read `planning_proposal` | Direct Java/worker fixture returned a persisted proposal with `human_confirmation_required`; production slots and weather constraints still require verified inputs. |
| `planification` — month/week/list | Browse plans | `GET /api/v1/irrigation/parcels/{parcelId}/plans` with Spring page parameters; response includes status, scientific proposal, scheduled start/end, confirmation and revision fields | List endpoint exists; month/week filtering is client-side. There is no calendar-specific endpoint. |
| `planification` — create/confirm/reject/cancel | Confirm or cancel a human-reviewed proposal | `POST /api/v1/irrigation/plans` with `calculationJobId`, optional revision and slot; `POST /plans/{planId}/confirm`, `/reject` or `/cancel` | `CANCELLED` is persisted, subject to no recorded execution. Rejected/cancelled/superseded plans cannot become completed irrigation. |
| `planification` — “Synchroniser la météo” | Fetch weather | No irrigation or weather-sync endpoint is available in this service | **BLOCKED** pending an authenticated, provenance/issue-time-aware weather provider and contract. |
| `irrigations` — history/filter/table/detail | Compare recommendations and completed watering | `GET .../recommendations` plus `GET /api/v1/irrigation/parcels/{parcelId}/executions`; calculation results include recommendation; execution DTO has net/gross mm, volume m³, duration minutes, method and timestamps | APIs return source records; Angular must join them and calculate display deltas. There is no aggregate comparison endpoint. Demo rows are not real records. |
| `irrigations` — record actual irrigation | Save a completed intervention | `POST /api/v1/irrigation/parcels/{parcelId}/executions`; request includes `executedAt`, `netDoseMm`, `grossDoseMm`, `volumeM3`, `durationMinutes`, `method`, optional confirmed `planId` and notes | Backend endpoint exists. Units are explicit in DTO names. No physical actuator is triggered. |
| Home dashboard — irrigation card/event | Show parcel-specific latest result | Select a verified parcel, then call parcel dashboard and calculation status/history as needed | Home card values in `dashboard-demo.ts` are static; the dashboard needs Angular API wiring and a real selected parcel. |
| Filters and export | Filter by farm, parcel, crop, method, period; export | Parcel-scoped APIs support pagination; plan/recommendation/execution data can be filtered client-side where fields are present | `farmId`/`cropId` are request context, not verified relationships. A trusted parcel/farm/crop source is needed before presenting these filters as authoritative. |

## Context and access requirements

The request contract can carry crop stage/date/type, soil type, field capacity,
wilting point, root depth, depletion, crop/stress coefficients, area, method,
efficiency, flow rate, constraints and per-value provenance. A07 input also
supports measured root-zone moisture, regional-history provenance, weather
records with issue/valid/received timestamps, and verified irrigation history.
The irrigation service does not own those source records. Parcel Service must
provide an authoritative parcel/farm/crop/area/soil relationship; Sensor Service
or another qualified telemetry provider must provide timestamped, quality-
labelled moisture; a weather provider must supply issue-time-aware forecasts.
Those links/contracts are not currently available to this service. It verifies
parcel access with the caller token, but cannot independently verify the
submitted farm and crop relationship.

All calls require a Keycloak bearer token with the service audience. Do not send
an Angular-supplied `userId`; ownership is derived from JWT `sub`.

The direct-path acceptance used a temporary, local-only RS256 identity and
parcel authorization fixture; production authentication remained enabled and
the fixture was removed afterward. Live Keycloak, Parcel Service ownership,
cross-user authorization, Gateway/Config Server/Eureka availability, and
trusted weather/sensor/agronomy sources remain external validations. The local
and pre-existing full irrigation-engine containers are both active consumers
of `irrigation.engine.requests`; the two-worker arrangement is intentional in
the current environment and must be considered when deploying a single-worker
production topology. Historical queues were preserved: the last observed
`irrigation.service.results` backlog was 134 messages (no consumer), and
`irrigation.service.quarantine` held 37. No queue purge is part of startup.

From the repository root, start only the irrigation service and local engine
using the existing images and shared broker; the external broker and PostgreSQL
must already be available:

```powershell
$compose = @(
  '--env-file', 'Ard Al Khair Backend\.env',
  '--env-file', 'Ard Al Khair AI\irrigation-engine\.env',
  '-f', 'Ard Al Khair Backend\compose.yml',
  '--profile', 'irrigation'
)
docker compose @compose up -d --no-deps irrigation-engine irrigation-service
```

## Angular integration readiness

The endpoints cover the main request/status/dashboard/history, proposal/plan
confirmation, execution recording, and recalculation-settings flows. The
screens are not currently connected: shared buttons call `action()`, forms
write to in-memory demo state, and charts render fixture arrays. A frontend
implementation is required even for supported flows. Full screen parity also
needs weather synchronization, verified farm/crop context, and data-provider
integration. Plan cancellation has a backend endpoint but still needs Angular
API wiring. Therefore the templates are **not currently connectable without
frontend work**, and the backend is not yet a complete replacement for every
demo affordance.

# AMQP integration handover

The backend had no running or configured RabbitMQ broker when this integration
was prepared. The existing Compose stack now defines one private RabbitMQ
4.1-management broker with configurable credentials, a persistent named
volume, and a healthcheck. It is not host-published and is not shared with an
unrelated broker.

The FastAPI process starts one Pika 1.5.1 consumer thread when
`ARD_AMQP_ENABLED=true`. It dispatches existing API functions and shares the
same singleton TimesFM runtime. Pika is pinned separately in
`requirements-amqp.txt`; it is not added to the scientific dependency lock.
Exchange, durable queues, retry TTL, DLQ routing, confirms, correlation,
idempotency and payload contracts are defined in the backend AsyncAPI and JSON
Schema files.

The backend parent uses Spring Boot 4.2.0. No Spring AMQP dependency or message
consumer exists yet. Jackson is not declared directly, while existing
source/tests use `com.fasterxml.jackson.annotation` and
`tools.jackson.databind`; verify effective Boot-managed artifacts when the
Java adapter is implemented. Do not change FAO-56 calculations, TimesFM
behavior, the frozen protocol, or `a07.v1`.

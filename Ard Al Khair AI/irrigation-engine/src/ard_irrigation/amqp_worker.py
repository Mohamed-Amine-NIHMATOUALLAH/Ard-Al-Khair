"""RabbitMQ adapter for the existing scientific API functions."""
from __future__ import annotations

import base64
from contextlib import closing
from concurrent.futures import Future, ThreadPoolExecutor
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
import hashlib
import json
import logging
import os
from pathlib import Path
import sqlite3
from threading import Event
from typing import Any, Literal
import uuid

import pika
from pydantic import BaseModel, ConfigDict, Field, ValidationError, field_validator

from . import api

logger = logging.getLogger(__name__)

CONTRACT_VERSION = "a07.v1"
EXCHANGE = "irrigation.engine"
REQUEST_QUEUE = "irrigation.engine.requests"
RESULT_QUEUE = "irrigation.engine.results"
RETRY_QUEUE = "irrigation.engine.retry"
DLQ_QUEUE = "irrigation.engine.dlq"
REQUEST_ROUTING_KEY = "irrigation.engine.request"
RESULT_ROUTING_KEY = "irrigation.engine.result"
RETRY_ROUTING_KEY = "irrigation.engine.retry"
DLQ_ROUTING_KEY = "irrigation.engine.dlq"
MAX_MESSAGE_BYTES = 2 * 1024 * 1024
UTC = timezone.utc


class RequestEnvelope(BaseModel):
    model_config = ConfigDict(extra="forbid")

    contract_version: Literal["a07.v1"]
    message_id: uuid.UUID
    correlation_id: str = Field(min_length=1, max_length=128)
    operation: Literal[
        "FORECAST",
        "WATER_NEEDS",
        "RECOMMENDATION",
        "SCHEDULE",
        "RECALCULATE",
        "SCENARIOS",
    ]
    issued_at: datetime
    expires_at: datetime
    payload: dict[str, Any]

    @field_validator("issued_at", "expires_at")
    @classmethod
    def require_timezone(cls, value: datetime) -> datetime:
        if value.tzinfo is None or value.utcoffset() is None:
            raise ValueError("issued_at and expires_at must include a timezone")
        return value


@dataclass(frozen=True)
class WorkerSettings:
    host: str
    port: int
    username: str
    password: str
    virtual_host: str
    heartbeat_seconds: int
    max_retries: int
    retry_ttl_ms: int
    state_path: Path

    @classmethod
    def from_env(cls) -> WorkerSettings:
        username = os.environ.get("ARD_AMQP_USER", "")
        password = os.environ.get("ARD_AMQP_PASSWORD", "")
        if not username or not password:
            raise ValueError("ARD_AMQP_USER and ARD_AMQP_PASSWORD are required")
        settings = cls(
            host=os.environ.get("ARD_AMQP_HOST", "rabbitmq"),
            port=int(os.environ.get("ARD_AMQP_PORT", "5672")),
            username=username,
            password=password,
            virtual_host=os.environ.get("ARD_AMQP_VHOST", "/ard-irrigation"),
            heartbeat_seconds=int(os.environ.get("ARD_AMQP_HEARTBEAT_SECONDS", "30")),
            max_retries=int(os.environ.get("ARD_AMQP_MAX_RETRIES", "3")),
            retry_ttl_ms=int(os.environ.get("ARD_AMQP_RETRY_TTL_MS", "5000")),
            state_path=Path(os.environ.get(
                "ARD_AMQP_STATE_PATH",
                "/var/lib/ard-irrigation/idempotency.sqlite3",
            )),
        )
        if (settings.port < 1 or settings.port > 65535
                or settings.heartbeat_seconds < 5
                or settings.max_retries < 0
                or settings.retry_ttl_ms < 100):
            raise ValueError("Invalid AMQP worker limits")
        return settings


class PermanentMessageError(ValueError):
    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code


@dataclass(frozen=True)
class DeliveryAction:
    kind: Literal["result", "retry", "dlq"]
    body: bytes
    properties: pika.BasicProperties
    failure_code: str | None = None
    failure_message: str | None = None


class IdempotencyStore:
    """Persist request digests and completed results across process restarts."""

    def __init__(self, path: Path):
        path.parent.mkdir(parents=True, exist_ok=True)
        self.path = path
        with closing(self._connect()) as connection:
            with connection:
                connection.execute(
                    """
                    CREATE TABLE IF NOT EXISTS completed_requests (
                        request_id TEXT PRIMARY KEY,
                        request_digest TEXT NOT NULL,
                        result_id TEXT NOT NULL,
                        result_body BLOB NOT NULL
                    )
                    """
                )

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self.path, timeout=10)
        connection.execute("PRAGMA journal_mode=WAL")
        connection.execute("PRAGMA synchronous=FULL")
        return connection

    def get(self, request_id: str, digest: str) -> tuple[str, bytes] | None:
        with closing(self._connect()) as connection:
            row = connection.execute(
                "SELECT request_digest, result_id, result_body "
                "FROM completed_requests WHERE request_id = ?",
                (request_id,),
            ).fetchone()
        if row is None:
            return None
        if row[0] != digest:
            raise PermanentMessageError(
                "message_id_conflict",
                "message_id was already used with a different request body",
            )
        return row[1], bytes(row[2])

    def put(self, request_id: str, digest: str, result_id: str, body: bytes) -> None:
        with closing(self._connect()) as connection:
            with connection:
                connection.execute(
                    "INSERT INTO completed_requests "
                    "(request_id, request_digest, result_id, result_body) "
                    "VALUES (?, ?, ?, ?)",
                    (request_id, digest, result_id, body),
                )


def _result_id(message_id: str) -> str:
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f"ard-al-khair:{CONTRACT_VERSION}:{message_id}"))


def _request_digest(envelope: RequestEnvelope) -> str:
    canonical = json.dumps(
        envelope.model_dump(mode="json"),
        sort_keys=True,
        separators=(",", ":"),
        ensure_ascii=False,
    ).encode("utf-8")
    return hashlib.sha256(canonical).hexdigest()


def _validate_properties(
    envelope: RequestEnvelope,
    properties: pika.BasicProperties | None,
) -> None:
    if properties is None or properties.message_id != str(envelope.message_id):
        raise PermanentMessageError("invalid_message_id", "AMQP message_id must match the envelope")
    if properties.correlation_id != envelope.correlation_id:
        raise PermanentMessageError(
            "invalid_correlation_id",
            "AMQP correlation_id must match the envelope",
        )


def _execute(envelope: RequestEnvelope) -> dict[str, Any]:
    handlers = {
        "FORECAST": (api.CalculationInput, api.forecast),
        "WATER_NEEDS": (api.CalculationInput, api.water_needs),
        "RECOMMENDATION": (api.CalculationInput, api.recommendation),
        "SCHEDULE": (api.ScheduleInput, api.schedule),
        "RECALCULATE": (api.RecalculationInput, api.recalculate),
        "SCENARIOS": (api.ScenariosInput, api.scenarios),
    }
    model, handler = handlers[envelope.operation]
    request = model.model_validate(envelope.payload)
    return api.DashboardResponse.model_validate(handler(request)).model_dump(mode="json")


def _is_abstention(payload: dict[str, Any]) -> bool:
    return any(
        isinstance(section, dict) and section.get("status") == "ABSTAINED"
        for section in payload.values()
    )


class AmqpWorker:
    def __init__(self, settings: WorkerSettings):
        self.settings = settings
        self.store = IdempotencyStore(settings.state_path)
        self._stop = Event()
        self._executor = ThreadPoolExecutor(
            max_workers=1,
            thread_name_prefix="irrigation-amqp",
        )
        self._connection: pika.BlockingConnection | None = None
        self._channel: pika.adapters.blocking_connection.BlockingChannel | None = None

    def stop(self) -> None:
        self._stop.set()
        connection = self._connection
        if connection is not None and connection.is_open:
            try:
                connection.add_callback_threadsafe(connection.close)
            except pika.exceptions.ConnectionWrongStateError:
                logger.debug("AMQP connection already closed during worker shutdown")
        self._executor.shutdown(wait=False, cancel_futures=True)

    def run(self) -> None:
        retry_delay = 1.0
        try:
            while not self._stop.is_set():
                try:
                    self._consume()
                    retry_delay = 1.0
                except Exception:
                    if not self._stop.is_set():
                        logger.exception("AMQP connection lost; reconnecting")
                        self._stop.wait(retry_delay)
                        retry_delay = min(retry_delay * 2, 30.0)
        finally:
            self._executor.shutdown(wait=False, cancel_futures=True)

    def _parameters(self) -> pika.ConnectionParameters:
        credentials = pika.PlainCredentials(
            self.settings.username,
            self.settings.password,
        )
        return pika.ConnectionParameters(
            host=self.settings.host,
            port=self.settings.port,
            virtual_host=self.settings.virtual_host,
            credentials=credentials,
            heartbeat=self.settings.heartbeat_seconds,
            blocked_connection_timeout=60,
            socket_timeout=5,
            connection_attempts=1,
        )

    def _declare_topology(
        self,
        channel: pika.adapters.blocking_connection.BlockingChannel,
    ) -> None:
        channel.exchange_declare(
            exchange=EXCHANGE,
            exchange_type="topic",
            durable=True,
        )
        channel.queue_declare(queue=REQUEST_QUEUE, durable=True)
        channel.queue_declare(queue=RESULT_QUEUE, durable=True)
        channel.queue_declare(
            queue=RETRY_QUEUE,
            durable=True,
            arguments={
                "x-message-ttl": self.settings.retry_ttl_ms,
                "x-dead-letter-exchange": EXCHANGE,
                "x-dead-letter-routing-key": REQUEST_ROUTING_KEY,
            },
        )
        channel.queue_declare(queue=DLQ_QUEUE, durable=True)
        for queue, routing_key in (
            (REQUEST_QUEUE, REQUEST_ROUTING_KEY),
            (RESULT_QUEUE, RESULT_ROUTING_KEY),
            (RETRY_QUEUE, RETRY_ROUTING_KEY),
            (DLQ_QUEUE, DLQ_ROUTING_KEY),
        ):
            channel.queue_bind(
                exchange=EXCHANGE,
                queue=queue,
                routing_key=routing_key,
            )
        channel.confirm_delivery()
        channel.basic_qos(prefetch_count=1)

    def _consume(self) -> None:
        connection = pika.BlockingConnection(self._parameters())
        self._connection = connection
        try:
            channel = connection.channel()
            self._channel = channel
            self._declare_topology(channel)
            channel.basic_consume(
                queue=REQUEST_QUEUE,
                on_message_callback=lambda ch, method, properties, body:
                    self._on_message(connection, ch, method, properties, body),
                auto_ack=False,
            )
            logger.info("Consuming AMQP requests from %s", REQUEST_QUEUE)
            channel.start_consuming()
        finally:
            self._channel = None
            self._connection = None
            if connection.is_open:
                connection.close()

    def _on_message(
        self,
        connection: pika.BlockingConnection,
        channel: pika.adapters.blocking_connection.BlockingChannel,
        method: pika.spec.Basic.Deliver,
        properties: pika.BasicProperties,
        body: bytes,
    ) -> None:
        future = self._executor.submit(self._process, body, properties)

        def completed(task: Future[DeliveryAction]) -> None:
            try:
                connection.add_callback_threadsafe(
                    lambda: self._complete(channel, method.delivery_tag, task)
                )
            except pika.exceptions.ConnectionWrongStateError:
                logger.warning("AMQP connection closed before delivery completion")

        future.add_done_callback(completed)

    def _process(
        self,
        body: bytes,
        properties: pika.BasicProperties | None,
    ) -> DeliveryAction:
        if len(body) > MAX_MESSAGE_BYTES:
            return self._dead_letter(body, properties, "message_too_large", "Request exceeds size limit")
        try:
            envelope = RequestEnvelope.model_validate_json(body)
            _validate_properties(envelope, properties)
        except (ValidationError, PermanentMessageError) as exc:
            code = exc.code if isinstance(exc, PermanentMessageError) else "invalid_request"
            return self._dead_letter(body, properties, code, "Request validation failed")

        now = datetime.now(UTC)
        if envelope.expires_at <= now:
            return self._dead_letter(
                body,
                properties,
                "request_expired",
                "Request expired before processing",
                envelope,
            )
        if envelope.issued_at > now + timedelta(minutes=1):
            return self._dead_letter(
                body,
                properties,
                "invalid_issued_at",
                "Request issue time is in the future",
                envelope,
            )

        digest = _request_digest(envelope)
        message_id = str(envelope.message_id)
        try:
            cached = self.store.get(message_id, digest)
        except PermanentMessageError as exc:
            return self._dead_letter(body, properties, exc.code, str(exc), envelope)
        if cached is not None:
            result_id, result_body = cached
            return self._result(result_id, result_body, envelope.correlation_id)

        try:
            result_payload = _execute(envelope)
        except ValidationError as exc:
            return self._dead_letter(
                body,
                properties,
                "invalid_payload",
                "Operation payload validation failed",
                envelope,
            )
        except ValueError as exc:
            return self._dead_letter(
                body,
                properties,
                "invalid_scientific_input",
                "Scientific input was rejected",
                envelope,
            )
        except Exception as exc:
            try:
                retry_count = self._retry_count(properties)
            except PermanentMessageError as retry_error:
                return self._dead_letter(
                    body,
                    properties,
                    retry_error.code,
                    "Invalid retry metadata",
                    envelope,
                )
            if retry_count < self.settings.max_retries and envelope.expires_at > now:
                headers = dict(properties.headers or {}) if properties is not None else {}
                headers["x-ard-retry-count"] = retry_count + 1
                retry_properties = self._properties(
                    properties,
                    correlation_id=envelope.correlation_id,
                    headers=headers,
                )
                logger.warning(
                    "Temporary AMQP processing failure (%s); retry %d/%d",
                    type(exc).__name__,
                    retry_count + 1,
                    self.settings.max_retries,
                )
                return DeliveryAction("retry", body, retry_properties)
            return self._dead_letter(
                body,
                properties,
                "processing_retries_exhausted",
                type(exc).__name__,
                envelope,
            )

        result_id = _result_id(message_id)
        status = "ABSTAINED" if _is_abstention(result_payload) else "COMPLETED"
        result_body = json.dumps(
            {
                "contract_version": CONTRACT_VERSION,
                "message_id": result_id,
                "correlation_id": envelope.correlation_id,
                "request_message_id": message_id,
                "operation": envelope.operation,
                "status": status,
                "result": result_payload,
            },
            ensure_ascii=False,
            separators=(",", ":"),
        ).encode("utf-8")
        self.store.put(message_id, digest, result_id, result_body)
        return self._result(result_id, result_body, envelope.correlation_id)

    def _retry_count(self, properties: pika.BasicProperties | None) -> int:
        headers = properties.headers or {} if properties is not None else {}
        value = headers.get("x-ard-retry-count", 0)
        if isinstance(value, bool) or not isinstance(value, int) or value < 0:
            raise PermanentMessageError("invalid_retry_count", "Invalid retry counter")
        return value

    def _properties(
        self,
        source: pika.BasicProperties | None,
        *,
        message_id: str | None = None,
        correlation_id: str | None = None,
        headers: dict[str, Any] | None = None,
    ) -> pika.BasicProperties:
        return pika.BasicProperties(
            content_type="application/json",
            content_encoding="utf-8",
            delivery_mode=2,
            message_id=message_id or (source.message_id if source else None),
            correlation_id=correlation_id or (source.correlation_id if source else None),
            headers=headers if headers is not None else (
                dict(source.headers or {}) if source is not None else {}
            ),
        )

    def _result(
        self,
        result_id: str,
        body: bytes,
        correlation_id: str,
    ) -> DeliveryAction:
        return DeliveryAction(
            "result",
            body,
            self._properties(
                None,
                message_id=result_id,
                correlation_id=correlation_id,
                headers={"contract_version": CONTRACT_VERSION},
            ),
        )

    def _dead_letter(
        self,
        body: bytes,
        properties: pika.BasicProperties | None,
        code: str,
        message: str,
        envelope: RequestEnvelope | None = None,
    ) -> DeliveryAction:
        request_id = (
            str(envelope.message_id) if envelope is not None
            else (properties.message_id if properties and properties.message_id else
                  hashlib.sha256(body).hexdigest())
        )
        correlation_id = (
            envelope.correlation_id if envelope is not None
            else (properties.correlation_id if properties else None)
        )
        failure_body = json.dumps(
            {
                "contract_version": CONTRACT_VERSION,
                "message_id": str(uuid.uuid5(uuid.NAMESPACE_URL, f"ard-al-khair:dlq:{request_id}")),
                "correlation_id": correlation_id,
                "request_message_id": request_id,
                "error": {
                    "code": code,
                    "message": message[:500],
                    "retryable": False,
                },
                "original_message_base64": base64.b64encode(body).decode("ascii"),
            },
            ensure_ascii=False,
            separators=(",", ":"),
        ).encode("utf-8")
        return DeliveryAction(
            "dlq",
            failure_body,
            self._properties(
                None,
                message_id=str(uuid.uuid5(uuid.NAMESPACE_URL, f"ard-al-khair:dlq:{request_id}")),
                correlation_id=correlation_id,
                headers={"x-ard-failure-code": code},
            ),
            failure_code=code,
            failure_message=message[:500],
        )

    def _publish(self, action: DeliveryAction) -> None:
        channel = self._channel
        if channel is None or channel.is_closed:
            raise pika.exceptions.ConnectionWrongStateError()
        routing_key = {
            "result": RESULT_ROUTING_KEY,
            "retry": RETRY_ROUTING_KEY,
            "dlq": DLQ_ROUTING_KEY,
        }[action.kind]
        channel.basic_publish(
            exchange=EXCHANGE,
            routing_key=routing_key,
            body=action.body,
            properties=action.properties,
            mandatory=True,
        )

    def _complete(
        self,
        channel: pika.adapters.blocking_connection.BlockingChannel,
        delivery_tag: int,
        future: Future[DeliveryAction],
    ) -> None:
        try:
            action = future.result()
            self._publish(action)
            channel.basic_ack(delivery_tag=delivery_tag)
        except Exception:
            logger.exception("AMQP outcome was not confirmed; requeueing request")
            try:
                if channel.is_open:
                    channel.basic_nack(delivery_tag=delivery_tag, requeue=True)
            except pika.exceptions.AMQPError:
                logger.exception("Could not nack request; broker will requeue on channel close")


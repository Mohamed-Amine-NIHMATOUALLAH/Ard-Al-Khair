from __future__ import annotations

from concurrent.futures import Future
from datetime import datetime, timedelta, timezone
import json
import tempfile
import unittest
import uuid
from pathlib import Path
from unittest.mock import Mock, patch

try:
    import pika
except ImportError:
    pika = None

if pika is not None:
    from ard_irrigation.amqp_worker import (
        AmqpWorker,
        DeliveryAction,
        RequestEnvelope,
        WorkerSettings,
    )


@unittest.skipIf(pika is None, "Install requirements-amqp.txt for AMQP adapter tests")
class AmqpWorkerTests(unittest.TestCase):
    def setUp(self) -> None:
        self.temp = tempfile.TemporaryDirectory()
        self.settings = WorkerSettings(
            host="localhost",
            port=5672,
            username="test",
            password="test",
            virtual_host="/",
            heartbeat_seconds=30,
            max_retries=2,
            retry_ttl_ms=100,
            state_path=Path(self.temp.name) / "state.sqlite3",
        )
        self.worker = AmqpWorker(self.settings)

    def tearDown(self) -> None:
        self.worker.stop()
        self.temp.cleanup()

    def envelope(self, payload: dict | None = None) -> RequestEnvelope:
        now = datetime.now(timezone.utc)
        return RequestEnvelope(
            contract_version="a07.v1",
            message_id=uuid.uuid4(),
            correlation_id=str(uuid.uuid4()),
            operation="FORECAST",
            issued_at=now,
            expires_at=now + timedelta(minutes=5),
            payload=payload or {},
        )

    def properties(self, envelope: RequestEnvelope, headers: dict | None = None):
        return pika.BasicProperties(
            content_type="application/json",
            delivery_mode=2,
            message_id=str(envelope.message_id),
            correlation_id=envelope.correlation_id,
            headers=headers or {},
        )

    def test_completed_request_replays_stable_result_without_reexecution(self) -> None:
        envelope = self.envelope()
        body = envelope.model_dump_json().encode()
        props = self.properties(envelope)
        with patch("ard_irrigation.amqp_worker._execute", return_value={"ok": True}) as execute:
            first = self.worker._process(body, props)
            duplicate = self.worker._process(body, props)
        self.assertEqual(first.kind, "result")
        self.assertEqual(duplicate.kind, "result")
        self.assertEqual(first.properties.message_id, duplicate.properties.message_id)
        self.assertEqual(first.body, duplicate.body)
        self.assertEqual(execute.call_count, 1)

    def test_invalid_message_is_transferred_to_dlq(self) -> None:
        action = self.worker._process(b"{not-json", pika.BasicProperties(message_id="bad"))
        self.assertEqual(action.kind, "dlq")
        self.assertEqual(action.properties.headers["x-ard-failure-code"], "invalid_request")
        failure = json.loads(action.body)
        self.assertEqual(failure["correlation_id"], None)
        self.assertEqual(failure["error"]["retryable"], False)

    def test_retry_counter_is_bounded_and_exhaustion_goes_to_dlq(self) -> None:
        envelope = self.envelope()
        body = envelope.model_dump_json().encode()
        props = self.properties(envelope)
        with patch("ard_irrigation.amqp_worker._execute", side_effect=OSError("temporary")):
            retry = self.worker._process(body, props)
            self.assertEqual(retry.kind, "retry")
            self.assertEqual(retry.properties.headers["x-ard-retry-count"], 1)
            exhausted = self.worker._process(
                body,
                self.properties(envelope, {"x-ard-retry-count": 2}),
            )
        self.assertEqual(exhausted.kind, "dlq")
        self.assertEqual(
            json.loads(exhausted.body)["error"]["code"],
            "processing_retries_exhausted",
        )

    def test_expired_request_is_dead_lettered_without_execution(self) -> None:
        envelope = self.envelope()
        envelope = envelope.model_copy(update={
            "issued_at": datetime.now(timezone.utc) - timedelta(minutes=2),
            "expires_at": datetime.now(timezone.utc) - timedelta(minutes=1),
        })
        body = envelope.model_dump_json().encode()
        with patch("ard_irrigation.amqp_worker._execute") as execute:
            action = self.worker._process(body, self.properties(envelope))
        self.assertEqual(action.kind, "dlq")
        self.assertEqual(json.loads(action.body)["error"]["code"], "request_expired")
        execute.assert_not_called()

    def test_message_id_reuse_with_different_body_is_rejected(self) -> None:
        original = self.envelope()
        body = original.model_dump_json().encode()
        with patch("ard_irrigation.amqp_worker._execute", return_value={"ok": True}):
            self.worker._process(body, self.properties(original))
        changed = original.model_copy(update={"payload": {"different": True}})
        action = self.worker._process(
            changed.model_dump_json().encode(),
            self.properties(changed),
        )
        self.assertEqual(action.kind, "dlq")
        self.assertEqual(json.loads(action.body)["error"]["code"], "message_id_conflict")

    def test_delivery_is_acked_only_after_confirmed_publish(self) -> None:
        channel = Mock()
        channel.is_open = True
        future: Future[DeliveryAction] = Future()
        future.set_result(DeliveryAction(
            "result",
            b"{}",
            pika.BasicProperties(message_id="result-id"),
        ))
        with patch("ard_irrigation.amqp_worker.logger"), patch.object(
            self.worker,
            "_publish",
            side_effect=OSError("nack"),
        ):
            self.worker._complete(channel, 9, future)
        channel.basic_ack.assert_not_called()
        channel.basic_nack.assert_called_once_with(delivery_tag=9, requeue=True)

        channel.reset_mock()
        channel.is_open = True
        with patch("ard_irrigation.amqp_worker.logger"), patch.object(
            self.worker,
            "_publish",
            return_value=None,
        ):
            self.worker._complete(channel, 10, future)
        channel.basic_ack.assert_called_once_with(delivery_tag=10)
        channel.basic_nack.assert_not_called()

    def test_pika_none_return_means_confirmed_publish_unless_exception(self) -> None:
        channel = Mock()
        channel.is_closed = False
        channel.basic_publish.return_value = None
        self.worker._channel = channel
        action = DeliveryAction(
            "result",
            b"{}",
            pika.BasicProperties(message_id="result-id"),
        )
        self.worker._publish(action)
        channel.basic_publish.assert_called_once()
        self.assertIsNone(channel.basic_publish.return_value)


if __name__ == "__main__":
    unittest.main()

"""End-to-end AMQP acceptance checks; run inside the engine container."""
from __future__ import annotations

from datetime import datetime, timedelta, timezone
import json
import time
import uuid

import pika

from ard_irrigation.amqp_worker import (
    CONTRACT_VERSION,
    EXCHANGE,
    REQUEST_ROUTING_KEY,
    RETRY_ROUTING_KEY,
    WorkerSettings,
)
from scripts.verify_extracted_release import _body


def _envelope(operation: str, payload: dict, *, message_id: str | None = None) -> dict:
    now = datetime.now(timezone.utc)
    return {
        "contract_version": CONTRACT_VERSION,
        "message_id": message_id or str(uuid.uuid4()),
        "correlation_id": str(uuid.uuid4()),
        "operation": operation,
        "issued_at": now.isoformat(),
        "expires_at": (now + timedelta(minutes=10)).isoformat(),
        "payload": payload,
    }


def _publish(channel, envelope: dict, routing_key: str = REQUEST_ROUTING_KEY,
             headers: dict | None = None) -> None:
    channel.basic_publish(
        exchange=EXCHANGE,
        routing_key=routing_key,
        body=json.dumps(envelope, separators=(",", ":")).encode(),
        properties=pika.BasicProperties(
            content_type="application/json",
            delivery_mode=2,
            message_id=envelope["message_id"],
            correlation_id=envelope["correlation_id"],
            headers=headers or {},
        ),
        mandatory=True,
    )


def _receive(channel, queue: str, expected: int, timeout: int = 240) -> list[dict]:
    deadline = time.monotonic() + timeout
    results = []
    while len(results) < expected and time.monotonic() < deadline:
        method, properties, body = channel.basic_get(queue, auto_ack=True)
        if method is None:
            time.sleep(0.1)
            continue
        results.append({
            "properties": properties,
            "body": json.loads(body),
        })
    if len(results) != expected:
        raise TimeoutError(f"Expected {expected} results; received {len(results)}")
    return results


def _receive_dlq(channel, queue: str, timeout: int = 30) -> dict:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        method, _, body = channel.basic_get(queue, auto_ack=True)
        if method is not None:
            return json.loads(body)
        time.sleep(0.1)
    raise TimeoutError("Expected dead-letter message was not received")


def _recalculation_payload(recommendation: dict, body: dict) -> dict:
    snapshot = {
        "as_of_date": "2026-07-01",
        "decision_date": "2026-07-01",
        "moisture_source": "field_rootzone",
        "rootzone_moisture_m3_m3": 0.12,
        "field_capacity_m3_m3": 0.30,
        "wilting_point_m3_m3": 0.10,
        "root_depth_m": 0.5,
        "depletion_fraction": 0.5,
        "kc": 1.05,
        "crop": "tomato",
        "growth_stage": "midseason",
        "irrigation_efficiency": 0.85,
        "area_m2": 1200.0,
        "flow_liters_per_minute": 300.0,
        "irrigation_method": "drip",
        "irrigation_history": [],
        "weather": [{"date": "2026-07-01", "et0_mm": 6.0, "effective_rain_mm": 0.0}],
    }
    return {
        "previous_snapshot": snapshot,
        "current_snapshot": {
            **snapshot,
            "weather": [{"date": "2026-07-01", "et0_mm": 7.0, "effective_rain_mm": 0.0}],
        },
        "previous_recommendation": recommendation,
        "current_moisture_history": body["calculation_request"]["soil_moisture"],
        "calculation_at": "2026-07-01T12:00:00Z",
        "significance_thresholds": {
            "date_change_days": 1.0,
            "volume_change_m3": 1.0,
            "dose_change_mm": 1.0,
        },
        "mode": "simulation",
        "synthetic": True,
    }


def run() -> dict:
    settings = WorkerSettings.from_env()
    connection = pika.BlockingConnection(pika.ConnectionParameters(
        host=settings.host,
        port=settings.port,
        virtual_host=settings.virtual_host,
        credentials=pika.PlainCredentials(settings.username, settings.password),
        heartbeat=settings.heartbeat_seconds,
        socket_timeout=5,
    ))
    channel = connection.channel()
    channel.confirm_delivery()
    result_queue = channel.queue_declare(
        queue="",
        exclusive=True,
        auto_delete=True,
    ).method.queue
    channel.queue_bind(
        exchange=EXCHANGE,
        queue=result_queue,
        routing_key="irrigation.engine.result",
    )
    dlq_queue = channel.queue_declare(
        queue="",
        exclusive=True,
        auto_delete=True,
    ).method.queue
    channel.queue_bind(
        exchange=EXCHANGE,
        queue=dlq_queue,
        routing_key="irrigation.engine.dlq",
    )
    results = []
    try:
        body = _body()
        requests = [
            ("FORECAST", body),
            ("WATER_NEEDS", body),
            ("RECOMMENDATION", body),
        ]
        envelopes = [_envelope(operation, payload) for operation, payload in requests]
        for envelope in envelopes:
            _publish(channel, envelope)
        first = _receive(channel, result_queue, 3)
        results.extend(first)
        by_operation = {item["body"]["operation"]: item["body"] for item in first}
        forecast = by_operation["FORECAST"]
        rows = forecast["result"]["soil_moisture_forecast"]
        assert [row["horizon_hours"] for row in rows] == [24, 48, 72]
        assert forecast["result"]["model_information"]["context_days"] == 512
        assert forecast["status"] == "COMPLETED"
        recommendation = by_operation["RECOMMENDATION"]["result"]["recommendation"]
        assert abs(recommendation["net_dose_mm"] - 47.1) < 1e-8
        assert abs(recommendation["gross_dose_mm"] - 47.1 / 0.85) < 1e-8
        assert abs(recommendation["total_water_volume_m3"] - 47.1 / 0.85 * 1.2) < 1e-8
        expected_duration = (47.1 / 0.85 * 1.2) / 18.0 * 60.0
        assert abs(recommendation["duration_minutes"] - expected_duration) < 1e-8

        schedule = {
            "mode": "simulation",
            "recommendation": recommendation,
            "available_slots": [{
                "start_at": "2026-07-01T13:00:00Z",
                "end_at": "2026-07-02T00:00:00Z",
                "flow_rate_m3_h": 18.0,
                "irrigation_method": "drip",
            }],
            "now": "2026-07-01T12:00:00Z",
            "synthetic": True,
        }
        scenarios = {
            "calculation": body,
            "alternatives": {
                "no_additional_irrigation": {},
                "proposed_irrigation": {"date": "2026-07-01", "net_dose_mm": 10.0},
                "postponed_irrigation": {"date": "2026-07-02", "net_dose_mm": 10.0},
            },
        }
        operational = _body(mode="operational")
        operational["calculation_request"]["weather"][0]["received_at"] = (
            "2026-07-01T12:01:00Z"
        )
        later = [
            _envelope("SCHEDULE", schedule),
            _envelope("RECALCULATE", _recalculation_payload(recommendation, body)),
            _envelope("SCENARIOS", scenarios),
            _envelope("RECOMMENDATION", operational),
        ]
        for envelope in later:
            _publish(channel, envelope)
        later_results = _receive(channel, result_queue, 4)
        results.extend(later_results)
        later_by_operation = {item["body"]["operation"]: item["body"] for item in later_results}
        proposal = later_by_operation["SCHEDULE"]["result"]["planning_proposal"]
        assert proposal and proposal["human_confirmation_required"] is True
        assert later_by_operation["RECALCULATE"]["result"]["recalculation"]
        assert len(
            later_by_operation["SCENARIOS"]["result"]["scenario_comparison"]["scenarios"]
        ) == 3
        assert later_by_operation["RECOMMENDATION"]["status"] == "ABSTAINED"
        assert all(
            item["body"]["correlation_id"] == item["properties"].correlation_id
            for item in results
        )

        duplicate = envelopes[0]
        _publish(channel, duplicate)
        duplicate_results = _receive(channel, result_queue, 1)
        assert duplicate_results[0]["body"]["message_id"] == forecast["message_id"]
        assert duplicate_results[0]["body"]["correlation_id"] == duplicate["correlation_id"]
        results.extend(duplicate_results)

        retry_request = _envelope("WATER_NEEDS", body)
        _publish(
            channel,
            retry_request,
            routing_key=RETRY_ROUTING_KEY,
            headers={"x-ard-retry-count": 1},
        )
        retry_result = _receive(channel, result_queue, 1, timeout=30)
        assert retry_result[0]["body"]["request_message_id"] == retry_request["message_id"]
        results.extend(retry_result)

        malformed = b"{broken-json"
        channel.basic_publish(
            exchange=EXCHANGE,
            routing_key=REQUEST_ROUTING_KEY,
            body=malformed,
            properties=pika.BasicProperties(
                content_type="application/json",
                delivery_mode=2,
                message_id=str(uuid.uuid4()),
                correlation_id=str(uuid.uuid4()),
            ),
            mandatory=True,
        )
        dead_letter = _receive_dlq(channel, dlq_queue)
        assert dead_letter["error"]["code"] == "invalid_request"

        expired = _envelope("WATER_NEEDS", body)
        expired["issued_at"] = (datetime.now(timezone.utc) - timedelta(minutes=2)).isoformat()
        expired["expires_at"] = (datetime.now(timezone.utc) - timedelta(minutes=1)).isoformat()
        _publish(channel, expired)
        expired_letter = _receive_dlq(channel, dlq_queue)
        assert expired_letter["error"]["code"] == "request_expired"

        connection.close()
        return {
            "status": "PASS",
            "operations": sorted({item["body"]["operation"] for item in results}),
            "published_result_count": len(results),
            "correlation_ids_match": True,
            "duplicate_result_id_stable": True,
            "retry_queue_ttl_route": "PASS",
            "invalid_message_dlq_code": dead_letter["error"]["code"],
            "expired_message_dlq_code": expired_letter["error"]["code"],
            "timesfm": {
                "loaded": True,
                "context_days": 512,
                "horizons_hours": [24, 48, 72],
                "synthetic_history_count": 512,
            },
            "fao56_net_dose_mm": recommendation["net_dose_mm"],
            "fao56_gross_dose_mm": recommendation["gross_dose_mm"],
            "fao56_volume_m3": recommendation["total_water_volume_m3"],
            "fao56_duration_minutes": recommendation["duration_minutes"],
            "operational_abstention": "ABSTAINED",
        }
    finally:
        if connection.is_open:
            connection.close()


if __name__ == "__main__":
    print(json.dumps(run(), indent=2))

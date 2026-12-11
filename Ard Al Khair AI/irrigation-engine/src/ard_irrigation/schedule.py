from contextlib import closing, contextmanager
from datetime import date, datetime
from enum import StrEnum
import csv
import hashlib
import json
from math import isfinite
from pathlib import Path
import sqlite3
from typing import ContextManager, Protocol

from .contracts import IrrigationHistory, IrrigationSchedule, RecalculationEvent
from .agronomy import water_recommendation


class Status(StrEnum):
    PROPOSED = "PROPOSED"
    PLANNED = "PLANNED"
    CONFIRMED = "CONFIRMED"
    IN_PROGRESS = "IN_PROGRESS"
    COMPLETED = "COMPLETED"
    CANCELLED = "CANCELLED"


class Trigger(StrEnum):
    WEATHER = "new_forecast"
    MOISTURE = "new_moisture"
    RAIN = "observed_rain"
    IRRIGATION = "completed_irrigation"
    PARCEL = "parcel_parameters_changed"
    STAGE = "growth_stage_changed"
    PERIODIC = "periodic_check"


def canonical(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, allow_nan=False, separators=(",", ":"))


def token(*parts):
    return hashlib.sha256(canonical(parts).encode()).hexdigest()


def numeric(value, name, allow_zero=False):
    if type(value) not in (int, float) or not isfinite(value) or value < 0 or (not allow_zero and value == 0):
        raise ValueError(f"Invalid {name}")
    return value


class Transaction(Protocol):
    def get(self, identifier: str) -> dict | None: ...
    def all(self) -> list[dict]: ...
    def put(self, row: dict, action: str, actor: str, at: str) -> None: ...
    def event(self, identifier: str) -> dict | None: ...
    def record_event(self, payload: dict) -> None: ...
    def changes(self, identifier: str) -> list[dict]: ...
    def events(self) -> list[dict]: ...


class ScheduleStorage(Protocol):
    def transaction(self) -> ContextManager[Transaction]: ...


class SQLiteStorage:
    def __init__(self, path):
        self.path = Path(path)
        with self.transaction() as tx:
            tx.db.execute("CREATE TABLE IF NOT EXISTS operations (id TEXT PRIMARY KEY, body TEXT NOT NULL)")
            tx.db.execute("CREATE TABLE IF NOT EXISTS operation_audit (seq INTEGER PRIMARY KEY, id TEXT NOT NULL, body TEXT NOT NULL)")
            tx.db.execute("CREATE TABLE IF NOT EXISTS recalc (id TEXT PRIMARY KEY, body TEXT NOT NULL)")

    @contextmanager
    def transaction(self):
        with closing(sqlite3.connect(self.path, timeout=5)) as connection, connection:
            connection.execute("BEGIN IMMEDIATE")
            yield SQLiteTransaction(connection)


class SQLiteTransaction:
    def __init__(self, database):
        self.db = database

    def get(self, identifier):
        result = self.db.execute("SELECT body FROM operations WHERE id=?", (identifier,)).fetchone()
        return json.loads(result[0]) if result else None

    def all(self):
        return [json.loads(body) for (body,) in self.db.execute("SELECT body FROM operations ORDER BY id")]

    def put(self, row, action, actor, at):
        before = self.get(row["id"])
        self.db.execute("INSERT INTO operations VALUES (?,?) ON CONFLICT(id) DO UPDATE SET body=excluded.body",
                        (row["id"], canonical(row)))
        audit = {"action":action, "actor":actor, "at":at, "before":before, "after":row}
        self.db.execute("INSERT INTO operation_audit (id, body) VALUES (?,?)", (row["id"], canonical(audit)))

    def event(self, identifier):
        result = self.db.execute("SELECT body FROM recalc WHERE id=?", (identifier,)).fetchone()
        return json.loads(result[0]) if result else None

    def record_event(self, payload):
        self.db.execute("INSERT INTO recalc VALUES (?,?)", (payload["id"], canonical(payload)))

    def changes(self, identifier):
        items = self.db.execute("SELECT body FROM operation_audit WHERE id=? ORDER BY seq", (identifier,))
        return [json.loads(body) for (body,) in items]

    def events(self):
        return [json.loads(body) for (body,) in self.db.execute("SELECT body FROM recalc")]


class Schedule:
    def __init__(self, storage: ScheduleStorage, clock):
        self.storage, self.clock = storage, clock

    def _now(self):
        now = self.clock()
        if now.utcoffset() is None:
            raise ValueError("Timezone-aware clock required")
        return now

    @staticmethod
    def _check_duplicate(tx, row, excluding=()):
        key = (row["parcel"], row["date"], row["method"], row["synthetic"])
        terminals = {Status.CANCELLED, Status.PROPOSED}
        for existing in tx.all():
            if (existing["id"] not in excluding and existing["status"] not in terminals
                    and key == (existing["parcel"], existing["date"], existing["method"], existing["synthetic"])):
                raise ValueError("Duplicate parcel, day and irrigation method")

    @staticmethod
    def _response(row):
        return IrrigationSchedule(data=row, source=row["source"], timestamps={"date":row["date"]},
                                  units={"recommended_mm":"mm gross","applied_mm":"mm gross","duration_min":"min"},
                                  quality={"synthetic":row["synthetic"]})

    def create(self, parcel, on, mm, method, actor, *, synthetic=False):
        now = self._now()
        if on < now.date() or not parcel or not method or not actor:
            raise ValueError("Future/current date and parcel, method and actor required")
        numeric(mm, "gross mm")
        identifier = token("planned", parcel, on.isoformat(), method, synthetic)
        row = {"id":identifier,"parcel":parcel,"date":on.isoformat(),"recommended_mm":mm,"method":method,
               "status":Status.PLANNED,"source":"manual","synthetic":synthetic, "revision":1}
        with self.storage.transaction() as tx:
            existing = tx.get(identifier)
            if existing and existing == row:
                return self._response(existing)
            self._check_duplicate(tx, row)
            if existing:
                raise ValueError("Existing operation ID")
            tx.put(row, "create", actor, now.isoformat())
        return self._response(row)

    def get(self, identifier):
        with self.storage.transaction() as tx:
            row = tx.get(identifier)
        if row is None:
            raise KeyError(identifier)
        return self._response(row)

    def list(self, parcel=None):
        with self.storage.transaction() as tx:
            rows = sorted(tx.all(), key=lambda row: (row["date"], row["id"]))
        return [self._response(row) for row in rows if parcel is None or row["parcel"] == parcel]

    def change(self, identifier, revision, actor, *, status=None, on=None, mm=None):
        now = self._now()
        allowed = {Status.PLANNED:{Status.CONFIRMED, Status.CANCELLED},
                   Status.CONFIRMED:{Status.IN_PROGRESS, Status.CANCELLED},
                   Status.IN_PROGRESS:{Status.CANCELLED}}
        with self.storage.transaction() as tx:
            row = tx.get(identifier)
            if not actor or not row or revision != row["revision"] or row["status"] not in allowed:
                raise ValueError("Invalid actor, stale revision, or immutable operation")
            if status is not None and status not in allowed[row["status"]]:
                raise ValueError("Invalid status transition")
            if (on is not None or mm is not None) and row["status"] != Status.PLANNED:
                raise ValueError("Only planned operations can be edited directly")
            if on is not None:
                if on < now.date():
                    raise ValueError("Past scheduling date")
                row["date"] = on.isoformat()
            if mm is not None:
                row["recommended_mm"] = numeric(mm, "gross mm")
            if status is not None:
                if status == Status.CONFIRMED and date.fromisoformat(row["date"]) < now.date():
                    raise ValueError("Past scheduling date")
                row["status"] = status
            self._check_duplicate(tx, row, excluding=(identifier,))
            row["revision"] += 1
            tx.put(row, "change", actor, now.isoformat())
        return self._response(row)

    def decide_proposal(self, identifier, accept, actor):
        now = self._now()
        if type(accept) is not bool or not actor:
            raise ValueError("Explicit human decision and actor required")
        with self.storage.transaction() as tx:
            proposal = tx.get(identifier)
            if not proposal or proposal["status"] != Status.PROPOSED:
                raise ValueError("Pending proposal required")
            old_id = proposal.get("replaces")
            if accept:
                if proposal["date"] < now.date().isoformat():
                    raise ValueError("Past scheduling date")
                old = tx.get(old_id) if old_id else None
                if old_id and (not old or old["revision"] != proposal["replaces_revision"]
                               or old["status"] not in {Status.PLANNED, Status.CONFIRMED}
                               or old["date"] < now.date().isoformat()):
                    raise ValueError("Existing operation changed since proposal")
                self._check_duplicate(tx, proposal, excluding=(identifier, old_id))
                if old:
                    old.update(status=Status.CANCELLED, revision=old["revision"]+1)
                    tx.put(old, "superseded_by_human", actor, now.isoformat())
            proposal.update(status=Status.PLANNED if accept else Status.CANCELLED, revision=proposal["revision"]+1)
            tx.put(proposal, "accept" if accept else "reject", actor, now.isoformat())
        return self._response(proposal)

    def record_actual(self, *, event_id, parcel, on, applied_mm, duration_min, method, actor,
                      planned_id=None, synthetic=False):
        now = self._now()
        numeric(applied_mm, "applied gross mm")
        numeric(duration_min, "actual duration")
        if on > now.date() or not all((event_id, parcel, method, actor)):
            raise ValueError("A completed operation needs a nonfuture date and identifiable actor")
        fingerprint = token(parcel, on.isoformat(), applied_mm, duration_min, method, planned_id, synthetic)
        identifier = planned_id or token("actual", parcel, event_id, synthetic)
        with self.storage.transaction() as tx:
            old = tx.get(identifier)
            if old and old.get("completion_event") == event_id:
                if old.get("actual_fingerprint") != fingerprint:
                    raise ValueError("Completion event ID reused with different data")
                return self._response(old)
            if planned_id:
                if (not old or old["status"] not in {Status.CONFIRMED, Status.IN_PROGRESS}
                        or (old["parcel"], old["method"], old["synthetic"]) != (parcel, method, synthetic)):
                    raise ValueError("A matching confirmed or in-progress operation is required")
            elif old:
                raise ValueError("Actual operation ID already exists")
            row = {**(old or {}),"id":identifier,"parcel":parcel,"date":on.isoformat(),"method":method,
                   "status":Status.COMPLETED,"source":old["source"] if old else "manual",
                   "synthetic":synthetic,"recommended_mm":old["recommended_mm"] if old else None,
                   "scheduled_date":old["date"] if old else None,"applied_mm":applied_mm,
                   "duration_min":duration_min,"revision":old["revision"]+1 if old else 1,
                   "completion_event":event_id,"actual_fingerprint":fingerprint}
            if any(item["id"] != identifier and item["parcel"] == parcel and item["synthetic"] == synthetic
                   and item.get("completion_event") == event_id for item in tx.all()):
                raise ValueError("Duplicate completion event")
            self._check_duplicate(tx, row, excluding=(identifier,))
            tx.put(row, "record_actual", actor, now.isoformat())
        return self._response(row)

    def history(self, parcel, *, include_synthetic=False):
        with self.storage.transaction() as tx:
            rows = []
            for row in tx.all():
                if row["parcel"] != parcel or row["status"] != Status.COMPLETED or row["synthetic"] and not include_synthetic:
                    continue
                expected = row["recommended_mm"]
                difference = None if expected is None else row["applied_mm"] - expected
                rows.append({**row, "difference_mm":difference,
                             "absolute_difference_mm": abs(difference) if difference is not None else None,
                             "relative_difference_pct":100*difference/expected if expected else None,
                             "changes":tx.changes(row["id"])})
        return IrrigationHistory(data={"operations":sorted(rows,key=lambda row:row["date"]),"parcel":parcel},
                                 source="irrigation records",units={"applied_mm":"mm gross","duration_min":"min",
                                                                   "relative_difference_pct":"%"},
                                 quality={"includes_synthetic":include_synthetic})


def export_irrigation_csv(history, path):
    fields = ["id","date","parcel","method","source","status","synthetic","recommended_mm","applied_mm","duration_min",
              "difference_mm","absolute_difference_mm","relative_difference_pct"]
    with Path(path).open("w", newline="", encoding="utf-8") as handle:
        writer = csv.DictWriter(handle, fieldnames=fields, extrasaction="ignore")
        writer.writeheader()
        writer.writerows(history.data["operations"])


def recalculate_event(schedule, *, parcel, trigger, event_id, snapshot, method, replaces=None, synthetic=False,
                      period_hours=None):
    now = schedule._now()
    if not parcel or not method or not event_id:
        raise ValueError("Parcel, method and event ID are required")
    trigger = Trigger(trigger)
    identifier = token(parcel, trigger, event_id, synthetic)
    fingerprint = token(snapshot, method, replaces)
    with schedule.storage.transaction() as tx:
        existing = tx.event(identifier)
        if existing:
            if period_hours is None and existing["fingerprint"] != fingerprint:
                raise ValueError("Event ID reused with different data")
            return RecalculationEvent(data=existing, source="local rule engine",timestamps={"processed_at":existing["at"]})
        if period_hours is not None:
            last = max((datetime.fromisoformat(event["at"]) for event in tx.events()
                        if event["parcel"] == parcel and event["synthetic"] == synthetic
                        and event["trigger"] == Trigger.PERIODIC), default=None)
            if last is not None and (now.timestamp() - last.timestamp()) < period_hours * 3600:
                return RecalculationEvent(data={"status":"not_due","parcel":parcel},source="local rule engine",
                                          timestamps={"checked_at":now.isoformat()})
        response = water_recommendation(snapshot, synthetic=synthetic)
        recommended = response.data
        on = recommended["recommended_date"]
        old = tx.get(replaces) if replaces else None
        if replaces and (not old or old["parcel"] != parcel or old["method"] != method or old["synthetic"] != synthetic
                         or old["date"] < now.date().isoformat()
                         or old["status"] not in {Status.PLANNED, Status.CONFIRMED}):
            raise ValueError("A matching future operation is required for rescheduling")
        proposal = None
        if on and on >= now.date().isoformat() and (not old or (old["date"],old["recommended_mm"]) !=
                                                    (on,recommended["recommended_water_mm"])):
            proposal = {"id":token(identifier,"proposal"),"parcel":parcel,"date":on,"method":method,
                        "recommended_mm":recommended["recommended_water_mm"],"status":Status.PROPOSED,
                        "revision":1,"source":"AI","synthetic":synthetic,"replaces":replaces,
                        "replaces_revision":old["revision"] if old else None}
            tx.put(proposal,"propose","rule engine",now.isoformat())
        outcome = {"id":identifier,"parcel":parcel,"trigger":trigger,"event_id":event_id,"at":now.isoformat(),
                   "synthetic":synthetic,"fingerprint":fingerprint,"proposal":proposal,
                   "recommendation":response.to_dict(),
                   "status":"human_review_required" if proposal or (old and recommended["irrigation_recommended"] is False)
                   else "no_schedule_change"}
        if old and recommended["irrigation_recommended"] is False:
            outcome["review_existing_id"] = old["id"]
        tx.record_event(outcome)
    return RecalculationEvent(data=outcome, source="local rule engine", timestamps={"processed_at":now.isoformat()})


def periodic_check(schedule, frequency_hours, **inputs):
    if frequency_hours not in (6,12,24):
        raise ValueError("Frequency must be 6, 12 or 24 hours")
    now = schedule._now()
    bucket = int(now.timestamp()) // (frequency_hours*3600)
    return recalculate_event(schedule, trigger=Trigger.PERIODIC, event_id=f"{frequency_hours}:{bucket}",
                             period_hours=frequency_hours, **inputs)

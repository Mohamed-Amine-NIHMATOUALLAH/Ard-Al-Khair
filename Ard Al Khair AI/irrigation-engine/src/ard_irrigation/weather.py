from abc import ABC, abstractmethod
from dataclasses import asdict, dataclass
from datetime import UTC, datetime, timedelta
from email.utils import parsedate_to_datetime
from hashlib import sha256
import json
from math import isfinite
from pathlib import Path
import tempfile
import time
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from zoneinfo import ZoneInfo

from .contracts import WeatherCurrent, WeatherForecast

ENDPOINT = "https://api.open-meteo.com/v1/forecast"
CURRENT = "temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m,wind_gusts_10m,weather_code,surface_pressure".split(",")
HOURLY = CURRENT + ["precipitation_probability", "shortwave_radiation", "et0_fao_evapotranspiration"]
DAILY = ("temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max,"
         "wind_speed_10m_max,wind_gusts_10m_max,shortwave_radiation_sum,et0_fao_evapotranspiration,weather_code").split(",")
SECTIONS = {"current": CURRENT, "hourly": HOURLY, "daily": DAILY}


@dataclass(frozen=True)
class Point:
    id: str
    latitude: float
    longitude: float
    timezone: str

    def __post_init__(self):
        if not self.id or not (-90 <= self.latitude <= 90 and -180 <= self.longitude <= 180):
            raise ValueError("Explicit point ID and valid coordinates required")
        ZoneInfo(self.timezone)


class WeatherError(RuntimeError):
    pass


class WeatherProvider(ABC):
    @abstractmethod
    def fetch(self, point: Point) -> dict:
        """Return a JSON envelope with provenance, point, and unmodified payload."""


class OpenMeteoProvider(WeatherProvider):
    def __init__(self, timeout=12, attempts=3, opener=urlopen, sleeper=time.sleep):
        if timeout <= 0 or type(attempts) is not int or attempts < 1:
            raise ValueError("Positive timeout and attempts required")
        self.timeout, self.attempts, self.opener, self.sleeper = timeout, attempts, opener, sleeper

    def fetch(self, point):
        query = {name: ",".join(keys) for name, keys in SECTIONS.items()}
        query.update(latitude=point.latitude, longitude=point.longitude, timezone=point.timezone,
                     forecast_days=7, wind_speed_unit="ms", timeformat="unixtime")
        url = ENDPOINT + "?" + urlencode(query)
        for attempt in range(self.attempts):
            delay = 2 ** attempt
            try:
                with self.opener(Request(url, headers={"Accept": "application/json"}), timeout=self.timeout) as response:
                    if response.status != 200 or not response.url.startswith("https://"):
                        raise WeatherError(f"Unexpected transport status {response.status}")
                    payload = json.load(response)
                    return {"payload": payload, "point": asdict(point), "source": "Open-Meteo",
                            "retrieved_at": datetime.now(UTC).isoformat(), "http_status": response.status,
                            "url": url, "mode": "live"}
            except HTTPError as exc:
                reason = f"HTTP {exc.code}" + (" quota/rate limit" if exc.code == 429 else "")
                if exc.code not in (408, 429, 500, 502, 503, 504):
                    raise WeatherError(reason) from exc
                retry = exc.headers.get("Retry-After") if exc.headers else None
                if retry:
                    try:
                        pause = float(retry) if retry.isdigit() else (parsedate_to_datetime(retry) - datetime.now(UTC)).total_seconds()
                    except (ValueError, TypeError):
                        pause = delay
                    if pause > 20:
                        raise WeatherError(f"{reason}, retry after {pause:.0f}s") from exc
                    delay = max(delay, pause)
            except (URLError, TimeoutError, OSError) as exc:
                reason = str(exc)
            except (UnicodeError, ValueError) as exc:
                raise WeatherError("Invalid JSON response") from exc
            if attempt + 1 < self.attempts:
                self.sleeper(delay)
        raise WeatherError(f"Weather request failed: {reason}")


class MockWeatherProvider(WeatherProvider):
    def __init__(self, path):
        self.path = Path(path)

    def fetch(self, point):
        envelope = json.loads(self.path.read_text(encoding="utf-8-sig"))
        if envelope["point"] != asdict(point):
            raise WeatherError("Fixture point does not match request")
        return {**envelope, "mode": "fixture"}


class WeatherCache:
    def __init__(self, directory, ttl_hours=3):
        self.directory, self.ttl = Path(directory), timedelta(hours=ttl_hours)

    def get(self, provider, point, now=None):
        now = now or datetime.now(UTC)
        if isinstance(provider, MockWeatherProvider):
            return provider.fetch(point)
        self.directory.mkdir(parents=True, exist_ok=True)
        key = json.dumps([type(provider).__name__, asdict(point)], sort_keys=True).encode()
        path = self.directory / (sha256(key).hexdigest() + ".json")
        if path.exists():
            try:
                saved = json.loads(path.read_text(encoding="utf-8"))
                age = now - datetime.fromisoformat(saved["retrieved_at"])
                forecast = WeatherNormalizer(WeatherValidator(self.ttl.total_seconds() / 3600)).normalize(saved, now)[1]
            except (ValueError, KeyError, OSError, WeatherError):
                pass
            else:
                if timedelta(0) <= age <= self.ttl and forecast.quality["freshness"] == "fresh":
                    return {**saved, "mode": "cache"}
        envelope = provider.fetch(point)
        WeatherNormalizer().normalize(envelope, datetime.now(UTC))
        with tempfile.NamedTemporaryFile("w", dir=self.directory, delete=False, encoding="utf-8") as handle:
            json.dump(envelope, handle, allow_nan=False)
        temp = Path(handle.name)
        try:
            temp.replace(path)
        finally:
            temp.unlink(missing_ok=True)
        return envelope


def expected_unit(key, section):
    if key.startswith("temperature"):
        return "°C"
    if key.startswith(("relative_humidity", "precipitation_probability")):
        return "%"
    if key.startswith("wind_"):
        return "m/s"
    if key == "weather_code":
        return "wmo code"
    if key == "surface_pressure":
        return "hPa"
    if key == "shortwave_radiation_sum":
        return "MJ/m²"
    if key == "shortwave_radiation":
        return "W/m²"
    return "mm"


class WeatherValidator:
    def __init__(self, ttl_hours=3):
        self.ttl = timedelta(hours=ttl_hours)

    def validate(self, envelope, now):
        payload = envelope["payload"]
        point = envelope["point"]
        if not isinstance(payload, dict) or payload.get("error"):
            raise WeatherError("Invalid schema or mismatched timezone")
        timezone_matches = payload.get("timezone") == point["timezone"]
        if not timezone_matches and payload.get("timezone") in ("UTC", "GMT"):
            offset = payload.get("utc_offset_seconds")
            abbreviation = payload.get("timezone_abbreviation")
            expected_zone = ZoneInfo(point["timezone"])
            stamps = []
            for section in ("current", "hourly", "daily"):
                part = payload.get(section)
                if isinstance(part, dict):
                    section_stamps = part.get("time")
                    stamps.extend(section_stamps if isinstance(section_stamps, list) else [section_stamps])
            def has_zero_offset(stamp):
                if type(stamp) is not int:
                    return False
                try:
                    return datetime.fromtimestamp(stamp, UTC).astimezone(expected_zone).utcoffset() == timedelta(0)
                except (OverflowError, OSError, ValueError):
                    return False

            timezone_matches = (
                offset == 0
                and abbreviation in ("UTC", "GMT")
                and bool(stamps)
                and all(has_zero_offset(stamp) for stamp in stamps)
            )
        if not timezone_matches:
            raise WeatherError("Invalid schema or mismatched timezone")
        if any(not isinstance(payload.get(k), (int, float)) or not isfinite(payload[k])
               or abs(payload[k] - point[k]) > .5 for k in ("latitude", "longitude")):
            raise WeatherError("Missing or distant provider grid coordinates")
        zone = ZoneInfo(point["timezone"])
        missing = {}
        for section, keys in SECTIONS.items():
            part = payload.get(section)
            units = payload.get(section + "_units")
            if not isinstance(part, dict) or not isinstance(units, dict):
                raise WeatherError(f"Missing {section} section")
            stamps = [part.get("time")] if section == "current" else part.get("time")
            if not isinstance(stamps, list) or not stamps or units.get("time") != "unixtime" or any(type(stamp) is not int for stamp in stamps):
                raise WeatherError(f"Invalid {section} timestamps")
            times = [datetime.fromtimestamp(stamp, UTC).astimezone(zone) for stamp in stamps]
            if section == "hourly" and any(b - a != 3600 for a, b in zip(stamps, stamps[1:])):
                raise WeatherError("Hourly chronology invalid")
            if section == "daily" and (len(times) != 7 or any((b.date() - a.date()).days != 1 for a, b in zip(times, times[1:]))):
                raise WeatherError("Expected seven consecutive local dates")
            for key in keys:
                values = [part.get(key)] if section == "current" else part.get(key, [None] * len(stamps))
                if not isinstance(values, list) or len(values) != len(stamps):
                    raise WeatherError(f"Wrong length for {section}.{key}")
                unit = expected_unit(key, section)
                if key in part and str(units.get(key, "")).lower() != unit.lower():
                    raise WeatherError(f"Unexpected unit for {key}: {units.get(key)!r}")
                missing[f"{section}.{key}"] = values.count(None)
                for value in values:
                    if value is None:
                        continue
                    if type(value) not in (int, float) or not isfinite(value):
                        raise WeatherError(f"Nonfinite or nonnumeric {key}")
                    if unit == "%" and not 0 <= value <= 100 or unit == "°C" and not -90 <= value <= 65:
                        raise WeatherError(f"Out-of-range {key}")
                    if unit != "°C" and value < 0 or key == "surface_pressure" and value == 0:
                        raise WeatherError(f"Out-of-range {key}")
            if section == "daily":
                for low, high in zip(part.get("temperature_2m_min", [None] * 7), part.get("temperature_2m_max", [None] * 7)):
                    if low is not None and high is not None and low > high:
                        raise WeatherError("Daily minimum exceeds maximum")
        retrieved = datetime.fromisoformat(envelope["retrieved_at"])
        received = datetime.fromisoformat(envelope.get("received_at", envelope["retrieved_at"]))
        if retrieved.utcoffset() is None or received.utcoffset() is None:
            raise WeatherError("Weather retrieval and receipt timestamps must include a timezone")
        age = now - received
        dates = [datetime.fromtimestamp(stamp, UTC).astimezone(zone).date() for stamp in payload["daily"]["time"]]
        current = datetime.fromtimestamp(payload["current"]["time"], UTC)
        retrieval_day = retrieved.astimezone(zone).date()
        if (dates[0] != retrieval_day or not payload["hourly"]["time"][0] <= current.timestamp() <= payload["hourly"]["time"][-1]
                or abs(current - retrieved) > timedelta(hours=2)):
            raise WeatherError("Current/hourly/daily validity does not agree with the retrieval day")
        fresh = timedelta(minutes=-5) <= age <= self.ttl and dates[0] <= now.astimezone(zone).date() <= dates[-1]
        return {"freshness": "fresh" if fresh else "stale", "age_seconds": age.total_seconds(),
                "missing_counts": missing, "mode": envelope["mode"], "synthetic": bool(envelope.get("synthetic"))}


class WeatherNormalizer:
    def __init__(self, validator=None):
        self.validator = validator or WeatherValidator()

    def normalize(self, envelope, now=None):
        calculation_at = now or datetime.now(UTC)
        if calculation_at.utcoffset() is None or calculation_at.utcoffset() != timedelta(0):
            raise WeatherError("calculation_at must use UTC")
        quality = self.validator.validate(envelope, calculation_at)
        payload = envelope["payload"]
        point = envelope["point"]
        zone = ZoneInfo(point["timezone"])
        fmt = lambda stamp: datetime.fromtimestamp(stamp, UTC).astimezone(zone).isoformat()
        issue_at = payload.get("issue_at", payload.get("issued_at"))
        received_at = datetime.fromisoformat(
            envelope.get("received_at", envelope["retrieved_at"]).replace("Z", "+00:00")
        ).astimezone(UTC).isoformat().replace("+00:00", "Z")
        shared = dict(source=envelope["source"],
                      timestamps={
                          "retrieved_at": envelope["retrieved_at"],
                          "received_at": received_at,
                          "issue_at": issue_at,
                          "issued_at": issue_at,
                          "calculation_at": calculation_at.astimezone(UTC).isoformat().replace("+00:00", "Z"),
                      },
                      quality=quality, limits=("Provider model output, including current conditions.",))
        metadata = {"point": point, "provider_grid": {k: payload[k] for k in ("latitude", "longitude")},
                    "timezone": point["timezone"], "model": payload.get("model")}
        current = {"valid_at": fmt(payload["current"]["time"]),
                   **{k: payload["current"].get(k) for k in CURRENT}}
        series = {}
        for section in ("hourly", "daily"):
            part = payload[section]
            series[section] = [{"valid_at": fmt(stamp), **{k: part[k][i] if k in part else None for k in SECTIONS[section]}}
                               for i, stamp in enumerate(part["time"])]
        return WeatherCurrent(data={**metadata, "current": current}, units=payload["current_units"], **shared), WeatherForecast(
            data={**metadata, **series}, units={f"{section}.{key}": unit for section in ("hourly", "daily")
                                                for key, unit in payload[section + "_units"].items()}, **shared)

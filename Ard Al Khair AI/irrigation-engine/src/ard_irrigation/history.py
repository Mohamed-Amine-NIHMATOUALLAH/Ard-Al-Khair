from datetime import date
from pathlib import Path

import pandas as pd
import numpy as np

from .agronomy import et0_fao56
from .contracts import WeatherHistory

COLUMNS = {"temperature_min_c": "°C", "temperature_max_c": "°C", "temperature_mean_c": "°C",
           "relative_humidity_estimated": "%", "wind_speed_10m": "m/s", "precipitation_mm": "mm/day",
           "solar_radiation_mj": "MJ/m²/day", "dewpoint_c": "°C"}
UNITS = {**COLUMNS, "et0_mm": "mm/day"}


class Era5History:
    def __init__(self, dataset_dir):
        self.directory = Path(dataset_dir)

    def extract(self, start: date, end: date, *, grid_id=None, point=None, max_distance_km=40):
        if end < start or (grid_id is None) == (point is None):
            raise ValueError("Valid period and exactly one of grid_id or point required")
        frames = []
        available_years = []
        distance = None
        for year in range(start.year, end.year + 1):
            path = self.directory / f"Morocco_ERA5_Land_{year}.csv"
            if not path.is_file():
                continue
            available_years.append(year)
            frame = pd.read_csv(path, usecols=["date", "grid_id", "latitude", "longitude", *COLUMNS])
            if grid_id is None:
                cells = frame[["grid_id","latitude","longitude"]].drop_duplicates()
                lat1, lat2 = np.radians(point.latitude), np.radians(cells.latitude)
                dlon = np.radians(cells.longitude - point.longitude)
                hav = np.sin((lat2-lat1)/2)**2 + np.cos(lat1)*np.cos(lat2)*np.sin(dlon/2)**2
                distances = 12742 * np.arcsin(np.sqrt(np.clip(hav, 0, 1)))
                i = distances.idxmin()
                distance = float(distances.loc[i])
                if distance > max_distance_km:
                    raise ValueError("No ERA5 cell within search radius")
                grid_id = int(cells.loc[i, "grid_id"])
            frames.append(frame.loc[frame.grid_id.eq(grid_id) & frame.date.between(start.isoformat(), end.isoformat())])
        data = pd.concat(frames).sort_values("date") if frames else pd.DataFrame(columns=["date", *COLUMNS])
        if data.date.duplicated().any():
            raise ValueError("Duplicate ERA5 dates for selected grid")
        elevation = None
        if not data.empty:
            topo = pd.read_csv(self.directory / "Morocco_Copernicus_Topographie_1008_Grilles.csv")
            match = topo.loc[np.isclose(topo.era5_latitude, data.latitude.iloc[0], atol=1e-6, rtol=0)
                             & np.isclose(topo.era5_longitude, data.longitude.iloc[0], atol=1e-6, rtol=0)]
            if len(match) == 1:
                elevation = float(match.altitude_mean_m.iloc[0])
        data["et0_mm"] = None
        for idx, row in data.iterrows():
            if elevation is None:
                break
            try:
                data.at[idx, "et0_mm"] = et0_fao56(date.fromisoformat(row.date), row.latitude, elevation,
                                                   row.temperature_min_c, row.temperature_max_c, row.dewpoint_c,
                                                   row.wind_speed_10m, row.solar_radiation_mj)
            except ValueError:
                continue
        stats = {}
        for key in UNITS:
            values = data[key].dropna()
            stats[key] = {"count": len(values), "minimum": float(values.min()) if len(values) else None,
                          "maximum": float(values.max()) if len(values) else None,
                          "mean": float(values.mean()) if len(values) else None,
                          "sum": float(values.sum()) if len(values) and key in ("precipitation_mm", "et0_mm") else None}
        records = data.astype(object).where(pd.notna(data), None).to_dict("records")
        return WeatherHistory(data={"grid_id":grid_id, "distance_km":distance, "records":records, "statistics":stats,
                                    "elevation_m":elevation, "available_file_years":available_years, "point_id":point.id if point else None},
                              source="ERA5-Land reanalysis; Copernicus elevation for estimated ET0",
                              timestamps={"requested_start":start.isoformat(), "requested_end":end.isoformat()},
                              units=UNITS, quality={"missing_days":(end-start).days+1-len(records),
                                                   "classification":"reanalysis"},
                              limits=("ET0 estimated from export variables when available; sums cover available days only.",))


def export_weather_csv(history, path):
    import csv
    fields = ["date", "grid_id", "latitude", "longitude", *UNITS]
    with Path(path).open("w", newline="", encoding="utf-8") as handle:
        writer = csv.DictWriter(handle, fieldnames=fields)
        writer.writeheader()
        writer.writerows(history.data["records"])


def aggregate_weather(history, interval):
    """Summarize existing daily values by ISO week or calendar month, preserving coverage."""
    if interval not in ("week", "month"):
        raise ValueError("Expected week or month")
    groups = {}
    for row in history.data["records"]:
        day = date.fromisoformat(row["date"])
        year, week, _ = day.isocalendar()
        bucket = f"{year}-W{week:02}" if interval == "week" else day.strftime("%Y-%m")
        groups.setdefault(bucket, []).append(row)
    result = []
    for bucket, rows in groups.items():
        start, end = rows[0]["date"], rows[-1]["date"]
        values = {key: [row[key] for row in rows if row.get(key) is not None] for key in UNITS}
        summary = {key: (sum(series) if key in ("precipitation_mm","et0_mm") else
                         min(series) if key == "temperature_min_c" else
                         max(series) if key == "temperature_max_c" else sum(series)/len(series))
                   if series else None for key, series in values.items()}
        result.append({"period":bucket, "first_available":start, "last_available":end, "observed_days":len(rows),
                       "counts":{key:len(series) for key, series in values.items()}, **summary})
    return result

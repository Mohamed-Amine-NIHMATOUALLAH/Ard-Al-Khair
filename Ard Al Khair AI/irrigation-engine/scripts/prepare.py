import csv
import json
import re
from pathlib import Path

import numpy as np
import pandas as pd

CONFIG = json.loads(Path("configs/experiment.json").read_text())
DATA = Path(CONFIG["datasets"])
ERA = r"Morocco_ERA5_Land_(20\d\d)\.csv"
SMAP = r"Morocco_SMAP_(20\d\d)\.csv"
WEATHER = ["temperature_mean_c", "relative_humidity_estimated", "wind_speed_10m",
           "precipitation_mm", "solar_radiation_mj"]
SOIL = [f"volumetric_soil_water_layer_{i}" for i in range(1, 5)]
TOPO = ["altitude_mean_m", "altitude_std_m", "couverture_terre_pct"]


def inventory():
    with Path("reports/dataset_inventory.csv").open("w", newline="", encoding="utf-8") as handle:
        writer = csv.writer(handle)
        writer.writerow(["path", "relative_path", "bytes", "modified_ns", "columns"])
        for path in sorted(DATA.rglob("*")):
            if path.is_file():
                columns = ""
                if path.suffix.lower() == ".csv":
                    with path.open(encoding="utf-8-sig", errors="replace") as source:
                        columns = source.readline().strip()
                stat = path.stat()
                writer.writerow([path, path.relative_to(DATA), stat.st_size, stat.st_mtime_ns, columns])


def quality(frame, keys, numeric):
    coords = [name for name in frame if name in ("latitude", "longitude")]
    dates = pd.to_datetime(frame.date, errors="coerce") if "date" in frame else pd.Series(dtype="datetime64[ns]")
    return dict(rows=len(frame), missing=frame.isna().sum().to_dict(),
                duplicates=int(frame.duplicated(keys).sum()), unique_coordinates=len(frame[coords].drop_duplicates()) if coords else None,
                invalid_coordinates={name: int((~frame[name].between(-limit, limit)).sum())
                                     for name, limit in (("latitude", 90), ("longitude", 180)) if name in coords},
                invalid_dates=int(dates.isna().sum()), days=int(dates.nunique()),
                from_date=str(dates.min()), to_date=str(dates.max()),
                ranges={name: [float(frame[name].min()), float(frame[name].max())] for name in numeric
                        if frame[name].notna().any()},
                nonfinite={name: int(np.isinf(frame[name]).sum()) for name in numeric})


def main():
    inventory()
    mapping = pd.read_csv(DATA / "Morocco_SMAP_ERA5_Mapping_2020_Valide.csv")
    topo = pd.read_csv(DATA / "Morocco_Copernicus_Topographie_1008_Grilles.csv")
    report = {"units": {"SMAP": "m3/m3 assumed from schema; collection version unverified",
                       "ERA5_soil_m3_m3_depth_cm": [[0, 7], [7, 28], [28, 100], [100, 289]],
                       "precipitation": "mm/day from export header", "solar": "MJ/m2/day assumed",
                       "wind": "m/s assumed at 10 m", "temperature": "C", "humidity": "%",
                       "coordinates": "decimal degrees; CRS assumed WGS84",
                       "topography": "m and land coverage percent"},
              "existing_audit_continuity": pd.read_csv(DATA / "Audit_Continuite_GPS_SMAP_ERA5.csv").to_dict("records"),
              "files": {}, "joins": {}}
    mapping = mapping.merge(topo[["point_id", *TOPO, "era5_latitude", "era5_longitude"]],
                            on=["point_id", "era5_latitude", "era5_longitude"], validate="one_to_one")
    report["mapping"] = quality(mapping, ["grid_id"], ["distance_km", *TOPO])
    mapping = mapping.loc[mapping.couverture_terre_pct >= 50].copy()
    for axis in ("latitude", "longitude"):
        mapping[axis + "_key"] = (mapping["smap_" + axis] * 1e6).round().astype("int64")
    era_frames, smap_frames = [], []
    for path in sorted(DATA.glob("*.csv")):
        era, smap = re.fullmatch(ERA, path.name), re.fullmatch(SMAP, path.name)
        if era:
            frame = pd.read_csv(path, usecols=["date", "grid_id", "latitude", "longitude", *WEATHER, *SOIL])
            report["files"][path.name] = quality(frame, ["date", "grid_id"], ["latitude", "longitude", *WEATHER, *SOIL])
            frame = frame.merge(mapping[["grid_id", "era5_latitude", "era5_longitude", *TOPO]],
                                on="grid_id", validate="many_to_one")
            if not (np.allclose(frame.latitude, frame.era5_latitude, atol=1e-6, rtol=0)
                    and np.allclose(frame.longitude, frame.era5_longitude, atol=1e-6, rtol=0)):
                raise ValueError(f"ERA coordinates incompatible with mapping: {path}")
            era_frames.append(frame.drop(columns=["era5_latitude", "era5_longitude", *SOIL]))
        if smap:
            frame = pd.read_csv(path)
            report["files"][path.name] = quality(frame, ["date", "latitude", "longitude"],
                                                  ["latitude", "longitude", "sm_surface", "sm_rootzone"])
            if int(smap[1]) in CONFIG["years"]:
                for axis in ("latitude", "longitude"):
                    frame[axis + "_key"] = (frame[axis] * 1e6).round().astype("Int64")
                mapped = frame.merge(mapping[["grid_id", "latitude_key", "longitude_key"]],
                                     on=["latitude_key", "longitude_key"], validate="many_to_many")
                smap_frames.append(mapped[["date", "grid_id", "sm_surface", "sm_rootzone"]])
        if era or smap:
            print(f"Audited {path.name}", flush=True)
    for path in sorted(DATA.glob("Morocco_SMAP_ERA5_*2020.csv")):
        if "Mapping" in path.name:
            continue
        frame = pd.read_csv(path, usecols=["date", "grid_id", "sm_surface", "sm_rootzone"])
        report["files"][path.name] = quality(frame, ["date", "grid_id"], ["sm_surface", "sm_rootzone"])
    era, smap = pd.concat(era_frames), pd.concat(smap_frames)
    panel = era.merge(smap, on=["date", "grid_id"], validate="one_to_one")
    report["joins"] = dict(era_rows=len(era), smap_mapped_rows=len(smap), paired_rows=len(panel),
                           eligible_grids=int(mapping.grid_id.nunique()), paired_grids=int(panel.grid_id.nunique()))
    valid = panel.sm_rootzone.between(0, 1) & panel.sm_surface.between(0, 1)
    for column in WEATHER + TOPO:
        valid &= np.isfinite(panel[column])
    valid &= panel.precipitation_mm.ge(0) & panel.solar_radiation_mj.ge(0)
    valid &= panel.wind_speed_10m.ge(0) & panel.relative_humidity_estimated.between(0, 100)
    report["joins"]["qc_rejected_rows"] = int((~valid).sum())
    panel = panel.loc[valid].sort_values(["grid_id", "date"])
    panel.to_csv("data/processed/daily_panel.csv.gz", index=False, compression={"method": "gzip", "mtime": 0})
    Path("reports/data_quality_report.json").write_text(json.dumps(report, indent=2, allow_nan=False), encoding="utf-8")


if __name__ == "__main__":
    main()

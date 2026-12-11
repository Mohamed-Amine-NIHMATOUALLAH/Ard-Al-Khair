"""Build a source package and an integration bundle without models or raw datasets."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import tempfile
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
RELEASE_NAME = "ARD_AL_KHAIR_IRRIGATION_ENGINE_V1"
RELEASE_DIR = ROOT / RELEASE_NAME
PROJECT_FILES = (
    "pyproject.toml",
    "requirements-lock.txt",
    "requirements-runtime.txt",
    "requirements-dev.txt",
    "requirements-torch-cpu.txt",
    "requirements-amqp.txt",
)
CONFIG_FILES = (
    "a07_manifest.json",
    "engine.env.example",
    "experiment.json",
    "irrigation_engine_assets_manifest.json",
    "irrigation_release_manifest.json",
    "timesfm_provisioning.manifest.json",
    "timesfm_weights_manifest.json",
    "v2.json",
)
DOC_FILES = (
    "a07_backend_contracts.md",
    "a080_data_sources.md",
    "irrigation_fastapi.md",
)
INTEGRATION_DOC_FILES = (
    "DEPLOYMENT_GUIDE.md",
    "IRRIGATION_FIELD_MAPPING.md",
    "IRRIGATION_HANDOVER.md",
    "RABBITMQ_HANDOVER.md",
    "irrigation-openapi.json",
)
CONTAINER_FILES = (".dockerignore", ".env.example", "Dockerfile")
TEST_FILES = (
    "test_a07.py",
    "test_a07_acceptance.py",
    "test_a08_data_sources.py",
    "test_amqp_worker.py",
    "test_irrigation_api.py",
    "test_prepare_portable.py",
)
SCRIPT_FILES = (
    "a07_acceptance_scenarios.py",
    "amqp_acceptance.py",
    "build_irrigation_release.py",
    "irrigation_api_demo.py",
    "prepare.py",
    "prepare_portable.py",
    "run_irrigation_engine.ps1",
    "validate_irrigation_engine.py",
    "verify_extracted_release.py",
)
REPORT_FILES = (
    "a080_data_sources_report.json",
    "a080_data_sources_audit.md",
)

README = """# ARD AL KHAIR Irrigation Engine V1

Portable scientific package for TimesFM 2.5 forecasting and FAO-56 irrigation
calculations under the frozen `a07.v1` contract. The package is independent of
the main frontend and Spring Boot service.

## Requirements and launch

Use Python 3.12 and the exact versions in the requirement files. Install the
CPU wheel from the official PyTorch index before resolving the remaining pins:

```powershell
python -m pip install --no-deps -r requirements-torch-cpu.txt
python -m pip install -r requirements-runtime.txt
```

`requirements-torch-cpu.txt` uses
`https://download.pytorch.org/whl/cpu`; `--no-deps` keeps this install to the
pinned CPU wheel, and the runtime lock then
installs the remaining pinned dependencies without substituting a torch build.
These commands were validated in an independent Python 3.12.9 environment.
Set `PYTHONPATH=src` and run:

```powershell
./scripts/run_irrigation_engine.ps1 -BindHost 127.0.0.1 -Port 8000
```

For deployments outside the source tree, set `ARD_TIMESFM_MODEL_DIR` to the
unchanged model revision directory. Relative paths in engine configuration are
resolved from this package root. `ARD_TIMESFM_PROTOCOL_PATH` and
`ARD_TIMESFM_WEIGHTS_MANIFEST` can override the default references. See
`configs/engine.env.example`.

The adapter verifies the frozen protocol SHA-256 and the model config/weights
SHA-256 before loading. The frozen protocol, model weights (925,181,104 bytes),
and external/raw data are deliberately not in either archive; see
`ASSETS_MANIFEST.json`.
The frozen protocol contains legacy absolute personal paths in its
`model_directory`, `source_reports`, and `protected_files` metadata. They are
preserved unchanged to retain the protocol SHA-256; the adapter resolves model
weights from `ARD_TIMESFM_MODEL_DIR` instead. Keep the protocol local; its
portable relative path and checksum are recorded in
`configs/timesfm_provisioning.manifest.json`.

## Docker CPU deployment

The Linux image uses the pinned Python 3.12 runtime, one Uvicorn worker, and
listens on container port 8001. FastAPI is only attached to the internal
`backend` network; no host port is published. Copy `.env.example` to `.env`,
set both external asset paths, then run from the repository root:

```powershell
docker compose --env-file "Ard Al Khair AI/irrigation-engine/.env" up --build -d irrigation-engine
```

The model directory and frozen protocol are mounted read-only and are not copied
into the image. Do not push an image containing local evidence or credentials.

When `ARD_AMQP_ENABLED=true`, one Pika consumer thread shares this process and
the singleton TimesFM runtime. See the backend AsyncAPI and JSON Schema
contracts for the six operations, routing keys, correlation, retries and DLQ.

## API and verification

OpenAPI: `docs/integration/irrigation-openapi.json`. Nine API operations are
exposed under `/irrigation/`; examples are in `examples/api/`. Run software
tests with:

```powershell
$env:PYTHONPATH = 'src'
python -m unittest discover -s tests -v
```

`scripts/validate_irrigation_engine.py --verify-weights` checks the frozen
protocol, imports, OpenAPI operation set, and local model assets.

## Scientific and operational limits

TimesFM 2.5 remains zero-shot, CPU-only, with 231,289,280 parameters, a 512-day
input context and 24/48/72-hour horizons. SMAP is regional and is never
substituted for parcel root-zone measurements. The FAO-56 calculations do not
authorize actuation. As of the cited data audit, there are 0/512 qualified
consecutive daily SMAP observations and no trusted Open-Meteo issue timestamp;
operational use therefore abstains. Software, scientific, deployment and
agricultural validation are distinct and are not interchangeable.
"""

MODEL_CARD = """# Model card — TimesFM 2.5 irrigation engine

- Checkpoint: `google/timesfm-2.5-200m-pytorch`
- Immutable revision: `1d952420fba87f3c6dee4f240de0f1a0fbc790e3`
- Parameters: 231,289,280
- Input context: 512 consecutive daily regional observations
- Horizons: 24, 48 and 72 hours
- Execution: zero-shot PyTorch CPU inference; weights must match the shipped SHA-256 manifest
- Scientific contract: frozen A06 protocol and `a07.v1`

The model forecasts regional SMAP-scale soil moisture. It is not a parcel sensor,
does not establish calibrated probabilistic coverage, and does not issue
automatic irrigation commands. The FAO-56 water-balance and recommendation
components require explicit agronomic inputs and retain abstention when inputs
are missing or unqualified. The A08.0 source audit reports 0 of 512 qualified
daily observations and no trusted weather issue time; this release is not
agriculturally operationally validated.
"""

LICENSES = """# Licenses and notices

The project does not declare a license for its own source code in the supplied
repository; this package does not assign one. The TimesFM 2.5 checkpoint is
identified as Apache-2.0 in its model metadata. Direct runtime package license
metadata observed in the validated environment:

| Package | Version | License metadata |
|---|---:|---|
| NumPy | 2.5.5 | BSD-3-Clause, 0BSD, MIT, Zlib, CC0-1.0 |
| pandas | 3.1.2 | BSD-3-Clause |
| scikit-learn | 1.9.1 | BSD-3-Clause |
| joblib | 1.6.0 | BSD-3-Clause |
| LightGBM | 4.7.0 | MIT |
| XGBoost | 3.4.1 | Apache-2.0 |
| CatBoost | 1.2.10 | Apache-2.0 |
| FastAPI | 0.165.2 | MIT |
| Pydantic | 2.14.4 | MIT |
| Uvicorn | 0.56.0 | BSD-3-Clause |
| TimesFM | 2.0.2 | Apache-2.0 |
| PyTorch | 2.15.0+cpu | Apache-2.0 and bundled third-party licenses |
| huggingface-hub | 2.6.0 | Apache-2.0 |
| safetensors | 0.8.0 | Not declared in installed metadata |
| Transformers | 5.26.0 | Apache-2.0 |

This table is attribution metadata, not a substitute for the license texts
distributed with each dependency and model. Review the upstream package notices
before redistribution.
"""

CHANGELOG = """# Changelog

## V1.0.1 — deployment corrections

- Corrected the PowerShell bind-host parameter and CPU-wheel installation command.
- Added Linux CPU container files, read-only external asset mounts, portable
  provisioning metadata, and archive-specific SHA-256 sidecars.
- Preserved scientific sources, TimesFM weights, FAO-56 behavior, the frozen
  protocol and `a07.v1` unchanged.

## V1 — A08.1-P final engine packaging
- Added portable model/data configuration and pre-load integrity verification.
- Pinned the validated runtime dependency closure and test transport.
- Bundled engine source, A07/A08 examples, OpenAPI, focused tests and data-source
  evidence; excluded virtual environments, secrets, raw datasets and model weights.
- Preserved the frozen A06 protocol, TimesFM checkpoint, FAO-56 behavior and
  `a07.v1` contract.
- Operational data remains unqualified; no agricultural operational readiness is
  claimed.
"""

def _source_paths() -> list[Path]:
    paths = [ROOT / name for name in PROJECT_FILES]
    paths.extend(ROOT / name for name in CONTAINER_FILES)
    paths.extend(ROOT / "configs" / name for name in CONFIG_FILES)
    paths.extend(ROOT / "docs" / name for name in DOC_FILES)
    paths.extend(ROOT / "docs" / "integration" / name for name in INTEGRATION_DOC_FILES)
    paths.extend(sorted((ROOT / "src" / "ard_irrigation").glob("*.py")))
    paths.extend(sorted((ROOT / "examples").rglob("*.json")))
    paths.extend(ROOT / "tests" / name for name in TEST_FILES)
    paths.extend(ROOT / "scripts" / name for name in SCRIPT_FILES)
    paths.extend(ROOT / "reports" / name for name in REPORT_FILES)
    return paths


def _write_text(path: Path, content: str) -> None:
    path.write_text(content.rstrip() + "\n", encoding="utf-8")


def _hash(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _copy_release(paths: list[Path]) -> None:
    for source in paths:
        if not source.is_file():
            raise FileNotFoundError(f"Required release asset is missing: {source}")
        relative = source.relative_to(ROOT)
        destination = RELEASE_DIR / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, destination)
    for name, content in (
        ("README.md", README),
        ("MODEL_CARD.md", MODEL_CARD),
        ("LICENSES.md", LICENSES),
        ("CHANGELOG.md", CHANGELOG),
    ):
        _write_text(RELEASE_DIR / name, content)
    shutil.copyfile(
        RELEASE_DIR / "configs" / "irrigation_engine_assets_manifest.json",
        RELEASE_DIR / "ASSETS_MANIFEST.json",
    )
    entries = []
    for path in sorted(file for file in RELEASE_DIR.rglob("*") if file.is_file()
                       and file.name != "SHA256SUMS.txt"):
        entries.append(f"{_hash(path)}  {path.relative_to(RELEASE_DIR).as_posix()}")
    _write_text(RELEASE_DIR / "SHA256SUMS.txt", "\n".join(entries))


def _integration_paths() -> list[Path]:
    paths = [ROOT / name for name in PROJECT_FILES]
    paths.extend(ROOT / name for name in CONTAINER_FILES)
    paths.extend(ROOT / "configs" / name for name in CONFIG_FILES)
    paths.extend(sorted((ROOT / "src" / "ard_irrigation").glob("*.py")))
    paths.extend(ROOT / "docs" / "integration" / name for name in INTEGRATION_DOC_FILES)
    paths.extend(sorted((ROOT / "examples" / "api").glob("*.json")))
    paths.extend((
        ROOT / "examples" / "a080_unavailable_data_abstention.json",
        ROOT / "reports" / "a080_data_sources_report.json",
        ROOT / "reports" / "a080_data_sources_audit.md",
        ROOT / "scripts" / "run_irrigation_engine.ps1",
        ROOT / "scripts" / "prepare_portable.py",
        ROOT / "scripts" / "validate_irrigation_engine.py",
        ROOT / "scripts" / "verify_extracted_release.py",
        *(RELEASE_DIR / name for name in ("README.md", "MODEL_CARD.md", "LICENSES.md",
                                          "CHANGELOG.md", "ASSETS_MANIFEST.json")),
    ))
    return paths


def _write_archive(output: Path, paths: list[Path], *, release_prefix: bool) -> None:
    if output.exists():
        raise FileExistsError(f"Refusing to overwrite existing release archive: {output}")
    output.parent.mkdir(parents=True, exist_ok=True)
    handle = tempfile.NamedTemporaryFile(dir=output.parent, suffix=".part", delete=False)
    temporary = Path(handle.name)
    handle.close()
    try:
        checksum_entries = []
        with ZipFile(temporary, "w", compression=ZIP_DEFLATED, compresslevel=9) as archive:
            for path in sorted(set(paths)):
                if not path.is_file():
                    raise FileNotFoundError(f"Required archive asset is missing: {path}")
                relative = path.relative_to(RELEASE_DIR).as_posix() if path.is_relative_to(RELEASE_DIR) else path.relative_to(ROOT).as_posix()
                if relative == "SHA256SUMS.txt":
                    continue
                name = f"{RELEASE_NAME}/{relative}" if release_prefix else relative
                info = ZipInfo(name, date_time=(2020, 1, 1, 0, 0, 0))
                info.compress_type = ZIP_DEFLATED
                info.external_attr = 0o100644 << 16
                content = path.read_bytes()
                checksum_entries.append(
                    f"{hashlib.sha256(content).hexdigest()}  {relative}"
                )
                archive.writestr(info, content, compress_type=ZIP_DEFLATED, compresslevel=9)
            checksum_name = (
                f"{RELEASE_NAME}/SHA256SUMS.txt" if release_prefix else "SHA256SUMS.txt"
            )
            checksum_info = ZipInfo(checksum_name, date_time=(2020, 1, 1, 0, 0, 0))
            checksum_info.compress_type = ZIP_DEFLATED
            checksum_info.external_attr = 0o100644 << 16
            archive.writestr(
                checksum_info,
                ("\n".join(sorted(checksum_entries)) + "\n").encode("utf-8"),
                compress_type=ZIP_DEFLATED,
                compresslevel=9,
            )
        with ZipFile(temporary, "r") as archive:
            bad = archive.testzip()
            if bad is not None:
                raise ValueError(f"Archive integrity test failed at {bad}")
        temporary.replace(output)
    finally:
        temporary.unlink(missing_ok=True)


def _write_archive_checksum(archive: Path) -> Path:
    sidecar = archive.with_name(f"{archive.name}.sha256")
    if sidecar.exists():
        raise FileExistsError(f"Refusing to overwrite archive checksum: {sidecar}")
    sidecar.write_text(f"{_hash(archive)}  {archive.name}\n", encoding="ascii")
    return sidecar


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--desktop", type=Path, default=Path(os.environ.get(
        "ARD_RELEASE_DESKTOP", str(Path.home() / "Desktop")
    )))
    args = parser.parse_args()
    if RELEASE_DIR.exists():
        raise FileExistsError(f"Refusing to overwrite existing release directory: {RELEASE_DIR}")
    desktop = args.desktop.expanduser().resolve()
    outputs = (
        desktop / f"{RELEASE_NAME}_SOURCE.zip",
        desktop / f"{RELEASE_NAME}_INTEGRATION.zip",
        desktop / f"{RELEASE_NAME}_ASSETS_MANIFEST.json",
    )
    sidecars = [path.with_name(f"{path.name}.sha256") for path in outputs[:2]]
    existing = [path for path in (*outputs, *sidecars) if path.exists()]
    if existing:
        raise FileExistsError(f"Refusing to overwrite existing release artifacts: {existing}")
    source_paths = _source_paths()
    _copy_release(source_paths)
    desktop.mkdir(parents=True, exist_ok=True)
    source_zip, integration_zip, desktop_manifest = outputs
    _write_archive(source_zip, [path for path in RELEASE_DIR.rglob("*") if path.is_file()],
                   release_prefix=True)
    _write_archive(integration_zip, _integration_paths(), release_prefix=True)
    source_checksum = _write_archive_checksum(source_zip)
    integration_checksum = _write_archive_checksum(integration_zip)
    manifest = json.loads((RELEASE_DIR / "ASSETS_MANIFEST.json").read_text(encoding="utf-8"))
    manifest["delivery_artifacts"] = {}
    for label, artifact in (("source_archive", source_zip), ("integration_archive", integration_zip)):
        manifest["delivery_artifacts"][label] = {
            "filename": artifact.name,
            "bytes": artifact.stat().st_size,
            "sha256": _hash(artifact),
        }
    for label, artifact in (
        ("previous_source_archive", desktop / f"{RELEASE_NAME}_SOURCE_PREVIOUS_20261208.zip"),
        ("previous_integration_archive", desktop / f"{RELEASE_NAME}_INTEGRATION_PREVIOUS_20261208.zip"),
    ):
        if artifact.is_file():
            manifest["delivery_artifacts"][label] = {
                "filename": artifact.name,
                "bytes": artifact.stat().st_size,
                "sha256": _hash(artifact),
            }
    desktop_manifest.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({
        "release_directory": str(RELEASE_DIR),
        "source_archive": str(source_zip),
        "integration_archive": str(integration_zip),
        "assets_manifest": str(desktop_manifest),
        "source_archive_bytes": source_zip.stat().st_size,
        "source_archive_sha256": _hash(source_zip),
        "source_archive_checksum": str(source_checksum),
        "integration_archive_bytes": integration_zip.stat().st_size,
        "integration_archive_sha256": _hash(integration_zip),
        "integration_archive_checksum": str(integration_checksum),
        "source_file_count": sum(path.is_file() for path in RELEASE_DIR.rglob("*")),
    }, indent=2))


if __name__ == "__main__":
    main()

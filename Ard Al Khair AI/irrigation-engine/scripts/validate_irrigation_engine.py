"""Check release imports, frozen references, assets, and the OpenAPI route surface."""
from __future__ import annotations

import argparse
import hashlib
import importlib
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "src"))

from ard_irrigation.api import app  # noqa: E402
from ard_irrigation.timesfm_adapter import PROTOCOL_SHA256, TimesFMAdapter  # noqa: E402


EXPECTED_PATHS = {
    "/irrigation/health",
    "/irrigation/model-info",
    "/irrigation/data-status",
    "/irrigation/forecast",
    "/irrigation/water-needs",
    "/irrigation/recommendation",
    "/irrigation/scenarios",
    "/irrigation/schedule",
    "/irrigation/recalculate",
}


def validate(*, verify_weights: bool) -> dict:
    adapter = TimesFMAdapter()
    protocol_digest = hashlib.sha256(adapter.protocol_path.read_bytes()).hexdigest()
    if protocol_digest != PROTOCOL_SHA256:
        raise ValueError("Frozen A06 protocol SHA-256 mismatch")

    modules = sorted(
        "ard_irrigation." + path.stem
        for path in (ROOT / "src" / "ard_irrigation").glob("*.py")
        if path.stem != "__init__"
    )
    for module in modules:
        importlib.import_module(module)

    openapi = app.openapi()
    if set(openapi["paths"]) != EXPECTED_PATHS:
        raise ValueError("OpenAPI path set differs from the nine A07 API operations")
    weights_verified = False
    if verify_weights:
        adapter._verify_model_assets()
        weights_verified = True
    return {
        "protocol_sha256": protocol_digest,
        "api_operations": len(openapi["paths"]),
        "imported_package_modules": len(modules),
        "weights_verified": weights_verified,
        "weights_directory_exists": adapter.model_directory.is_dir(),
        "parameter_count": adapter.protocol["parameter_count"],
        "context_days": adapter.protocol["context_days"],
        "horizons_hours": adapter.protocol["horizons_hours"],
    }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--verify-weights", action="store_true")
    args = parser.parse_args()
    print(json.dumps(validate(verify_weights=args.verify_weights), indent=2))


if __name__ == "__main__":
    main()

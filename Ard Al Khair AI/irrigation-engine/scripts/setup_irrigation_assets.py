"""Install and verify the frozen irrigation assets with Python's standard library."""

import argparse
import hashlib
from http.client import HTTPException
import json
from pathlib import Path
import shutil
from tempfile import NamedTemporaryFile
from urllib.request import urlopen


ROOT = Path(__file__).resolve().parents[1]


def verify(path, record):
    size = path.stat().st_size
    if "bytes" in record and size != record["bytes"]:
        raise ValueError(f"{path}: expected {record['bytes']} bytes, found {size}")
    with path.open("rb") as source:
        digest = hashlib.file_digest(source, "sha256").hexdigest()
    if digest != record["sha256"]:
        raise ValueError(f"{path}: SHA-256 mismatch (found {digest})")
    print(f"OK  {path}  ({size} bytes, SHA-256 {digest})")


def install(destination, record, open_source):
    destination.parent.mkdir(parents=True, exist_ok=True)
    temporary = None
    try:
        with NamedTemporaryFile(dir=destination.parent, suffix=".part", delete=False) as staging:
            temporary = Path(staging.name)
            with open_source() as source:
                shutil.copyfileobj(source, staging, length=1024 * 1024)
        verify(temporary, record)
        if destination.exists():
            verify(destination, record)
        else:
            # The non-root Docker user must be able to read host bind mounts.
            temporary.chmod(0o644)
            temporary.replace(destination)
            print(f"Installed {destination}")
    finally:
        if temporary is not None:
            temporary.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Verify without writing or downloading")
    parser.add_argument("--protocol", type=Path, help="Path to the original protocol from a maintainer")
    args = parser.parse_args()
    try:
        manifest = json.loads((ROOT / "ASSETS_MANIFEST.json").read_text(encoding="utf-8"))
        model = json.loads((ROOT / manifest["model"]["manifest"]).read_text(encoding="utf-8"))
        protocol = manifest["protected_protocol"]
        protocol_path = ROOT / protocol["installation_path"]
        missing_model = []
        errors = []
        for name, record in model["files"].items():
            path = ROOT / "assets" / "timesfm" / name
            if not path.exists() and not args.check:
                missing_model.append((name, path, record))
                continue
            try:
                verify(path, record)
            except (OSError, ValueError) as exc:
                errors.append(str(exc))

        if protocol_path.exists():
            try:
                verify(protocol_path, protocol)
            except (OSError, ValueError) as exc:
                errors.append(str(exc))
        elif args.check or args.protocol is None:
            errors.append(f"{protocol_path} is missing. Obtain the original privately and pass --protocol PATH.")
        if errors:
            parser.exit(1, "\n".join(f"ERROR: {error}" for error in errors) + "\n")

        if not protocol_path.exists():
            install(protocol_path, protocol, lambda: args.protocol.open("rb"))
        base_url = f"https://huggingface.co/{model['model_id']}/resolve/{model['model_revision']}"
        for name, path, record in missing_model:
            print(f"Downloading {base_url}/{name}", flush=True)
            install(path, record, lambda: urlopen(f"{base_url}/{name}", timeout=60))
    except (OSError, ValueError, KeyError, HTTPException) as exc:
        parser.exit(1, f"ERROR: {exc}\n")


if __name__ == "__main__":
    main()

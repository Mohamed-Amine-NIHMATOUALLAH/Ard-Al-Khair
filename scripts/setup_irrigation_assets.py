#!/usr/bin/env python3
"""Install and verify the original local TimesFM assets from the pinned release."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import sys
import tempfile


ROOT = Path(__file__).resolve().parent.parent
BACKEND = ROOT / "Ard Al Khair Backend"
ENGINE = ROOT / "Ard Al Khair AI" / "irrigation-engine"
MANIFEST = ENGINE / "configs" / "timesfm_provisioning.manifest.json"


def configured_path(key, default):
    settings = BACKEND / ".env"
    values = {}
    if settings.is_file():
        for line in settings.read_text(encoding="utf-8").splitlines():
            name, separator, value = line.partition("=")
            if separator and name.strip() == key:
                values[key] = value.strip().strip("\"'")
    value = os.environ.get(key) or values.get(key)
    return BACKEND / Path(value).expanduser() if value else default


def verify(path, expected):
    if not path.is_file():
        raise ValueError(f"Fichier absent · {path}")
    if "bytes" in expected and path.stat().st_size != expected["bytes"]:
        raise ValueError(f"Taille différente du manifeste · {path}")
    with path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != expected["sha256"]:
            raise ValueError(f"Empreinte SHA-256 différente du manifeste · {path}")


def install(source, destination, expected):
    verify(source, expected)
    if source.resolve() == destination.resolve():
        return
    if destination.exists():
        verify(destination, expected)
        return
    destination.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(dir=destination.parent, delete=False) as temporary:
        staged = Path(temporary.name)
    try:
        shutil.copyfile(source, staged)
        verify(staged, expected)
        os.link(staged, destination)
    finally:
        staged.unlink(missing_ok=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Vérifier les fichiers locaux.")
    parser.add_argument("--weights", type=Path, help="Chemin vers model.safetensors d’origine.")
    parser.add_argument("--protocol", type=Path, help="Chemin vers protocol.json d’origine.")
    args = parser.parse_args()
    if args.check and (args.weights or args.protocol):
        parser.error("--check ne prend aucun fichier source")

    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    model = configured_path(manifest["model_directory_environment_variable"],
                            ENGINE / "assets" / "timesfm")
    protocol = manifest["protocol"]
    protocol_path = configured_path(protocol["environment_variable"],
                                    ENGINE / "assets" / "protocols" / "protocol.json")
    files = [
        (model / "config.json", manifest["required_files"]["config.json"],
         None if args.check else ENGINE / "assets" / "timesfm" / "config.json"),
        (model / "model.safetensors", manifest["required_files"]["model.safetensors"], args.weights),
        (protocol_path, protocol, args.protocol),
    ]
    success = True
    for destination, expected, source in files:
        try:
            if source is not None:
                install(source, destination, expected)
            verify(destination, expected)
            print(f"OK · {destination}")
        except (OSError, ValueError) as error:
            print(error, file=sys.stderr)
            success = False
    if not success:
        print(f"Poids · https://huggingface.co/{manifest['model_id']}/tree/{manifest['model_revision']}",
              file=sys.stderr)
        print("Le protocole d’origine est fourni par l’équipe. Utiliser --weights et --protocol pour installer les fichiers.",
              file=sys.stderr)
    return 0 if success else 1


if __name__ == "__main__":
    raise SystemExit(main())

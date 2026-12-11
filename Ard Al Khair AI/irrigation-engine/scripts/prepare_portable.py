"""Run the frozen data-preparation script with portable dataset path resolution."""
from __future__ import annotations

import importlib.util
import json
import os
from pathlib import Path


def resolve_dataset_directory(project_root: Path, configured: str | None = None) -> Path:
    root = project_root.resolve()
    value = configured or os.environ.get("ARD_DATASET_DIR")
    if not value:
        config_path = root / "configs" / "experiment.json"
        config = json.loads(config_path.read_text(encoding="utf-8"))
        value = config["datasets"]
    path = Path(value).expanduser()
    return (path if path.is_absolute() else root / path).resolve()


def main() -> None:
    project_root = Path(__file__).resolve().parents[1]
    original_directory = Path.cwd()
    try:
        os.chdir(project_root)
        source = project_root / "scripts" / "prepare.py"
        spec = importlib.util.spec_from_file_location("_ard_prepare_protected", source)
        if spec is None or spec.loader is None:
            raise ImportError(f"Unable to load protected preparation script: {source}")
        preparation = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(preparation)
        prepare = getattr(preparation, "main", None)
        if not callable(prepare):
            raise RuntimeError("Protected preparation script does not expose main()")
        setattr(preparation, "DATA", resolve_dataset_directory(project_root))
        prepare()
    finally:
        os.chdir(original_directory)


if __name__ == "__main__":
    main()

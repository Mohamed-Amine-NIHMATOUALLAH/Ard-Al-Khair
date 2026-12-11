import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from scripts.prepare_portable import resolve_dataset_directory


class PreparePortableTests(unittest.TestCase):
    def test_relative_configured_dataset_resolves_from_project_root(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            with patch.dict(os.environ, {}, clear=False):
                os.environ.pop("ARD_DATASET_DIR", None)
                resolved = resolve_dataset_directory(root, "data/external")
            self.assertEqual(resolved, (root / "data" / "external").resolve())

    def test_dataset_environment_override_accepts_relative_path(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            with patch.dict(os.environ, {"ARD_DATASET_DIR": "fixture/datasets"}):
                resolved = resolve_dataset_directory(root)
            self.assertEqual(resolved, (root / "fixture" / "datasets").resolve())


from pathlib import Path
from threading import RLock

import gc
import json

import numpy as np
import tensorflow as tf

from .predictor import (
    DiseasePredictor,
    sha256_file,
    extract_probabilities
)


BASE = Path(__file__).resolve().parents[1]


class ModelManager:

    def __init__(self):

        self.registry = json.loads(
            (
                BASE
                / "experimental/model_registry.json"
            ).read_text(encoding="utf-8")
        )

        self.lock = RLock()

        self.predictor = DiseasePredictor()

        self.reference = self.predictor.model

        self.reference_metadata = dict(
            self.predictor.metadata
        )

        self.experimental_model = None

        self.experimental_version = None

        self.experimental_metadata = None

        for name, info in self.registry["models"].items():

            path = BASE / info["path"]

            if sha256_file(path) != info["sha256"]:

                raise RuntimeError(
                    f"Integrite invalide : {name}"
                )

            classes_path = (
                path.parent / "class_names.json"
            )

            classes = json.loads(
                classes_path.read_text(
                    encoding="utf-8"
                )
            )

            if classes != self.predictor.classes:

                raise RuntimeError(
                    f"Ordre des classes invalide : {name}"
                )

    def load_experimental(self, version):

        if self.experimental_version == version:
            return

        info = self.registry["models"][version]

        path = BASE / info["path"]

        if sha256_file(path) != info["sha256"]:
            raise RuntimeError(
                "Integrite du modele invalide"
            )

        metadata = json.loads(
            (BASE / info["metadata"])
            .read_text(encoding="utf-8")
        )

        if metadata["model_version"] != version:
            raise RuntimeError(
                "Version incoherente"
            )

        if metadata["model_sha256"] != info["sha256"]:
            raise RuntimeError(
                "Metadonnees incoherentes"
            )

        self.predictor.model = self.reference

        self.experimental_model = None
        self.experimental_version = None
        self.experimental_metadata = None

        gc.collect()

        with tf.device("/CPU:0"):

            model = tf.keras.models.load_model(
                str(path),
                compile=False,
                safe_mode=True
            )

            if tuple(model.input_shape[1:]) != (
                224, 224, 3
            ):
                raise RuntimeError(
                    "Entree modele invalide"
                )

            outputs = model(
                np.zeros(
                    (1, 224, 224, 3),
                    dtype=np.float32
                ),
                training=False
            )

            disease, culture = extract_probabilities(
                outputs
            )

        if version == "V7.6-E3":

            if culture is None:
                raise RuntimeError(
                    "Tete culture manquante"
                )

            names = json.loads(
                (path.parent / "culture_names.json")
                .read_text(encoding="utf-8")
            )

            mapping = np.load(
                path.parent / "class-to-culture.npy",
                allow_pickle=False
            )

            if (
                len(names) != 14
                or len(set(names)) != 14
                or mapping.shape != (38,)
                or not np.issubdtype(
                    mapping.dtype,
                    np.integer
                )
                or mapping.min() < 0
                or mapping.max() >= 14
            ):
                raise RuntimeError(
                    "Taxonomie culture invalide"
                )

            for i, label in enumerate(
                self.predictor.classes
            ):

                if names[int(mapping[i])] != (
                    label.split("___", 1)[0]
                ):
                    raise RuntimeError(
                        "Mapping culture incoherent"
                    )

            metadata["culture_names"] = names

        elif culture is not None:

            raise RuntimeError(
                "Architecture inattendue"
            )

        self.experimental_model = model
        self.experimental_version = version
        self.experimental_metadata = metadata

    def predict(self, raw, culture, version):

        if version not in self.registry["models"]:

            raise ValueError(
                "Version non disponible"
            )

        with self.lock:

            try:

                if version == "V6":

                    self.predictor.model = self.reference

                    self.predictor.metadata = (
                        self.reference_metadata
                    )

                else:

                    self.load_experimental(version)

                    self.predictor.model = (
                        self.experimental_model
                    )

                    self.predictor.metadata = (
                        self.experimental_metadata
                    )

                result = self.predictor.predict(
                    raw,
                    culture
                )

                result["version_modele"] = version

                result["tracabilite"][
                    "version_modele"
                ] = version

                result["tracabilite"][
                    "modele_experimental"
                ] = version != "V6"

                if version != "V6":

                    result["message"] += (
                        " Version experimentale : "
                        "resultat non valide pour "
                        "un diagnostic autonome."
                    )

                return result

            finally:

                self.predictor.model = self.reference

                self.predictor.metadata = (
                    self.reference_metadata
                )

    def status(self):

        with self.lock:

            return {
                "default_model": "V7.6-E3",
                "reference_model": None,
                "available_models": list(
                    self.registry["models"]
                ),
                "loaded_experimental_model":
                    self.experimental_version,
                "automatic_switching": False,
                "human_review_required": True,
                "production_ready": False
            }

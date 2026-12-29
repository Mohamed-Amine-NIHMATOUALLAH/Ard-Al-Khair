from pathlib import Path
from datetime import datetime, timezone
from threading import Lock
from uuid import uuid4

import hashlib
import io
import json
import time
import warnings

import numpy as np
import tensorflow as tf

from PIL import Image, UnidentifiedImageError


BASE_DIR = Path(__file__).resolve().parents[1]

MODEL_DIR = BASE_DIR / "model"

MAX_IMAGE_BYTES = 10 * 1024 * 1024

MAX_IMAGE_PIXELS = 20_000_000

# Some cameras (including the Nikon source used in the audit set) save a
# multi-picture JPEG container. Pillow identifies those files as MPO even
# when the filename ends with `.jpg`; they can still be safely flattened to
# RGB by the preprocessing step below.
ALLOWED_FORMATS = {"JPEG", "MPO", "PNG", "WEBP"}

Image.MAX_IMAGE_PIXELS = MAX_IMAGE_PIXELS


def sha256_file(path):

    digest = hashlib.sha256()

    with open(path, "rb") as file:

        for chunk in iter(
            lambda: file.read(1024 * 1024),
            b""
        ):

            digest.update(chunk)

    return digest.hexdigest()


class InvalidImageError(ValueError):
    pass




def extract_probabilities(outputs):

    if isinstance(outputs, dict):
        values = list(outputs.values())

    elif isinstance(outputs, (list, tuple)):
        values = list(outputs)

    else:
        values = [outputs]

    disease = None
    culture = None

    for value in values:

        array = np.asarray(
            value.numpy()
            if hasattr(value, "numpy")
            else value
        )

        if array.shape == (1, 38):

            if disease is not None:
                raise RuntimeError(
                    "Sorties maladie ambigues"
                )

            disease = array[0]

        elif array.shape == (1, 14):

            if culture is not None:
                raise RuntimeError(
                    "Sorties culture ambigues"
                )

            culture = array[0]

        else:
            raise RuntimeError(
                f"Sortie inattendue : {array.shape}"
            )

    if disease is None:
        raise RuntimeError(
            "Sortie maladie absente"
        )

    for probabilities in (disease, culture):

        if probabilities is None:
            continue

        if not np.isfinite(probabilities).all():
            raise RuntimeError(
                "Probabilites non finies"
            )

        if (
            probabilities.min() < -1e-6
            or probabilities.max() > 1.000001
            or not np.isclose(
                probabilities.sum(),
                1.0,
                atol=1e-4
            )
        ):
            raise RuntimeError(
                "Distribution probabiliste invalide"
            )

    return disease, culture


class DiseasePredictor:

    def __init__(self):

        self.metadata = json.loads(
            (MODEL_DIR / "metadata.json")
            .read_text(encoding="utf-8")
        )

        self.policy = json.loads(
            (MODEL_DIR / "inference_policy.json")
            .read_text(encoding="utf-8")
        )

        self.classes = json.loads(
            (MODEL_DIR / "class_names.json")
            .read_text(encoding="utf-8")
        )

        model_path = MODEL_DIR / "model.keras"

        if sha256_file(model_path) != (
            self.metadata["model_sha256"]
        ):

            raise RuntimeError(
                "Integrite du modele invalide"
            )

        if len(self.classes) != 38:

            raise RuntimeError(
                "Nombre de classes invalide"
            )

        if len(set(self.classes)) != 38:

            raise RuntimeError(
                "Classes dupliquees"
            )

        with tf.device("/CPU:0"):

            self.model = tf.keras.models.load_model(
                str(model_path),
                compile=False,
                safe_mode=True
            )

        if tuple(self.model.input_shape[1:]) != (
            224, 224, 3
        ):

            raise RuntimeError(
                "Dimensions entree invalides"
            )

        output_shapes = self.model.output_shape

        if isinstance(output_shapes, dict):
            output_shapes = list(output_shapes.values())
        elif not isinstance(output_shapes, (list, tuple)):
            output_shapes = [output_shapes]

        output_dimensions = sorted(
            int(shape[-1])
            for shape in output_shapes
        )

        if output_dimensions != [14, 38]:

            raise RuntimeError(
                "Dimensions sortie invalides"
            )

        self.lock = Lock()

        self.cultures = sorted({

            label.split("___", 1)[0]

            for label in self.classes
        })

        self.aliases = {

            "pomme": "Apple",
            "pommier": "Apple",
            "myrtille": "Blueberry",
            "cerisier": "Cherry_(including_sour)",
            "cerise": "Cherry_(including_sour)",
            "mais": "Corn_(maize)",
            "maïs": "Corn_(maize)",
            "raisin": "Grape",
            "vigne": "Grape",
            "orange": "Orange",
            "oranger": "Orange",
            "peche": "Peach",
            "pêche": "Peach",
            "pecher": "Peach",
            "pêcher": "Peach",
            "poivron": "Pepper,_bell",
            "pomme de terre": "Potato",
            "framboise": "Raspberry",
            "soja": "Soybean",
            "courge": "Squash",
            "fraise": "Strawberry",
            "fraisier": "Strawberry",
            "tomate": "Tomato"
        }

        # Echauffement technique au demarrage.

        self.infer(
            np.zeros(
                (1, 224, 224, 3),
                dtype=np.float32
            )
        )

    def preprocess(self, raw):

        if not raw:

            raise InvalidImageError(
                "Image vide"
            )

        if len(raw) > MAX_IMAGE_BYTES:

            raise InvalidImageError(
                "Image superieure a 10 Mio"
            )

        try:

            with warnings.catch_warnings():

                warnings.simplefilter(
                    "error",
                    Image.DecompressionBombWarning
                )

                with Image.open(
                    io.BytesIO(raw)
                ) as image:

                    if image.format not in ALLOWED_FORMATS:

                        raise InvalidImageError(
                            "Format image non autorise"
                        )

                    if (
                        image.width * image.height
                        > MAX_IMAGE_PIXELS
                    ):

                        raise InvalidImageError(
                            "Resolution image excessive"
                        )

                    # MPO files are multi-picture containers rather than
                    # animated inputs. Pillow exposes their frame count, but
                    # the first frame is a valid still image for inference.
                    if (
                        image.format != "MPO"
                        and getattr(image, "n_frames", 1) != 1
                    ):

                        raise InvalidImageError(
                            "Image animee non acceptee"
                        )

                    image.verify()

                with Image.open(
                    io.BytesIO(raw)
                ) as image:

                    image = image.convert("RGB")

                    image = image.resize(
                        (224, 224),
                        Image.Resampling.BILINEAR
                    )

                    array = np.asarray(
                        image,
                        dtype=np.float32
                    )

        except InvalidImageError:

            raise

        except (
            UnidentifiedImageError,
            OSError,
            ValueError,
            Image.DecompressionBombError,
            Image.DecompressionBombWarning
        ) as exc:

            raise InvalidImageError(
                "Image invalide ou non exploitable"
            ) from exc

        return array[np.newaxis, ...]

    def infer(self, batch):

        with self.lock:

            # CPU privilegie pour la stabilite
            # du microservice HTTP local.

            with tf.device("/CPU:0"):

                outputs = self.model(
                    batch,
                    training=False
                )

            disease, culture = extract_probabilities(
                outputs
            )

            self.last_culture_probabilities = culture

        return disease

    def resolve_culture(self, culture):

        if culture is None:

            return None

        value = culture.strip().lower()

        if value in {
            "", "inconnue", "unknown"
        }:

            return None

        if value in self.aliases:

            return self.aliases[value]

        for supported in self.cultures:

            if supported.lower() == value:

                return supported

        return "UNSUPPORTED"

    def predict(self, raw, culture=None):

        start = time.perf_counter()

        batch = self.preprocess(raw)

        resolved = self.resolve_culture(culture)

        trace = {

            "request_id": str(uuid4()),

            "image_sha256":
                hashlib.sha256(raw).hexdigest(),

            "modele_sha256":
                self.metadata["model_sha256"],

            "timestamp":
                datetime.now(timezone.utc).isoformat(),

            "preprocessing":
                "RGB-PIL-bilinear-224-float32-0-255",

            "configuration":
                "global_38_classes",

            "seuil_calibre": None
        }

        response = {

            "statut": "hypothese_non_confirmee",

            "culture": culture,

            "resultat_principal": None,

            "resultats_secondaires": [],

            "score": None,

            "score_calibre": False,

            "abstention": True,

            "motif_abstention":
                "validation_terrain_insuffisante",

            "version_modele": self.metadata["model_version"],

            "verification_humaine_requise": True,

            "diagnostic_confirme": False,

            "tracabilite": trace,

            "message": self.policy["message_fr"]
        }

        if resolved == "UNSUPPORTED":

            response["statut"] = "abstention"

            response["motif_abstention"] = (
                "culture_non_prise_en_charge"
            )

            response["message"] = (
                "Cette culture n'est pas prise en charge."
            )

        else:

            probabilities = self.infer(batch)

            auxiliary = self.last_culture_probabilities

            if auxiliary is not None:

                names = self.metadata.get(
                    "culture_names"
                )

                if names is None or len(names) != 14:

                    raise RuntimeError(
                        "Taxonomie culture absente"
                    )

                index = int(np.argmax(auxiliary))

                trace["culture_auxiliaire"] = {
                    "culture": names[index],
                    "score": float(auxiliary[index]),
                    "score_calibre": False
                }

                trace["scores_cultures"] = [
                    {
                        "culture": name,
                        "score": float(auxiliary[i])
                    }
                    for i, name in enumerate(names)
                ]

                trace["architecture_sortie"] = (
                    "maladie_38_culture_14"
                )

            else:

                trace["architecture_sortie"] = (
                    "maladie_38"
                )

            allowed = np.arange(38)

            if resolved is not None:

                allowed = np.array([

                    i for i, label
                    in enumerate(self.classes)

                    if label.split("___", 1)[0]
                    == resolved

                ])

                trace["configuration"] = (
                    "culture_connue_scores_non_renormalises"
                )

            order = allowed[
                np.argsort(
                    -probabilities[allowed]
                )
            ][:3]

            hypotheses = []

            for index in order:

                label = self.classes[index]

                plant, disease = label.split(
                    "___", 1
                )

                hypotheses.append({

                    "classe": label,

                    "culture": plant,

                    "maladie": disease,

                    "score": float(
                        probabilities[index]
                    )
                })

            response["resultats_secondaires"] = (
                hypotheses
            )

            if hypotheses:
                response["resultat_principal"] = hypotheses[0]
                response["statut"] = "diagnostic_propose"
                response["abstention"] = False
                response["motif_abstention"] = None
                response["message"] = (
                    "Résultat proposé par le modèle (à valider par un conseiller agricole)."
                )

            response["score"] = float(
                probabilities[order[0]]
            )

            trace["culture_resolue"] = resolved

        trace["duree_ms"] = round(
            (time.perf_counter() - start) * 1000,
            3
        )

        return response

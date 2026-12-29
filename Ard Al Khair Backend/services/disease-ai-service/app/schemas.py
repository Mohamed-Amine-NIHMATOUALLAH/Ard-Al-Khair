from typing import Optional, List, Dict, Any
from pydantic import BaseModel


class PredictionItem(BaseModel):

    classe: str
    culture: str
    maladie: str
    score: float


class PredictionResponse(BaseModel):

    statut: str

    culture: Optional[str] = None

    resultat_principal: Optional[PredictionItem] = None

    resultats_secondaires: List[PredictionItem]

    score: Optional[float] = None

    score_calibre: bool = False

    abstention: bool

    motif_abstention: Optional[str] = None

    version_modele: str

    verification_humaine_requise: bool = True

    diagnostic_confirme: bool = False

    tracabilite: Dict[str, Any]

    message: str

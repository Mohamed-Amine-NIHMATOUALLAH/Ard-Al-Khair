package ma.ardalkhair.access.domain.model;

public enum StatutCompte {
    EN_ATTENTE,
    ACTIF,
    BLOQUE,
    DESACTIVE;

    public boolean permetTransitionVers(StatutCompte cible) {
        return switch (this) {
            case EN_ATTENTE -> cible == ACTIF;
            case ACTIF -> cible == BLOQUE || cible == DESACTIVE;
            case BLOQUE -> cible == ACTIF || cible == DESACTIVE;
            case DESACTIVE -> cible == ACTIF;
        };
    }
}

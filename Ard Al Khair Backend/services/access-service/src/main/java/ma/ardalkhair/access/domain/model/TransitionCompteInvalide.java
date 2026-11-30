package ma.ardalkhair.access.domain.model;

public final class TransitionCompteInvalide extends RuntimeException {
    public TransitionCompteInvalide(StatutCompte source, StatutCompte cible) {
        super("Transition de compte interdite : " + source + " vers " + cible);
    }
}

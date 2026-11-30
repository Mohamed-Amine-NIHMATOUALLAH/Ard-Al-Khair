package ma.ardalkhair.access.application.port.in;

import ma.ardalkhair.access.domain.model.Compte;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;

public interface ComptesPersonnels {
    Compte inscrireAgriculteur(IdentiteKeycloak identite);

    Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean emailVerifie);

    Compte consulterStatut(IdentiteKeycloak identite);

    Compte consulterProfilActif(IdentiteKeycloak identite);
}

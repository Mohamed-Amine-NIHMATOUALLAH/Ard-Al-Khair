package ma.ardalkhair.access.services;

import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;

public interface ComptesPersonnels {
    Compte inscrireAgriculteur(IdentiteKeycloak identite);

    Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean emailVerifie);

    Compte consulterStatut(IdentiteKeycloak identite);

    Compte consulterProfilActif(IdentiteKeycloak identite);
}

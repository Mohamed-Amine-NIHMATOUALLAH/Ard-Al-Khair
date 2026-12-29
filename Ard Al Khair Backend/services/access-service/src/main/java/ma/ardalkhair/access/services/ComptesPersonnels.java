package ma.ardalkhair.access.services;

import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.ProfilPersonnel;

public interface ComptesPersonnels {
    Compte inscrireAgriculteur(IdentiteKeycloak identite);

    Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean activationAutorisee);

    Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean activationAutorisee,
                                ProfilPersonnel profil);

    Compte consulterStatut(IdentiteKeycloak identite);

    Compte consulterProfilActif(IdentiteKeycloak identite);
}

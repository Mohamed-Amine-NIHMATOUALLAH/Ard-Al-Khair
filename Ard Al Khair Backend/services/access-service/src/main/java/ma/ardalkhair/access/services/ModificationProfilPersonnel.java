package ma.ardalkhair.access.services;

import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.ProfilPersonnel;

@FunctionalInterface
public interface ModificationProfilPersonnel {
    Compte modifier(IdentiteKeycloak identite, ProfilPersonnel modification, long version);
}

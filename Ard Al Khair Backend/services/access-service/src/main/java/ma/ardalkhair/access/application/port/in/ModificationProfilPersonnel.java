package ma.ardalkhair.access.application.port.in;

import ma.ardalkhair.access.domain.model.Compte;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;
import ma.ardalkhair.access.domain.model.ProfilPersonnel;

@FunctionalInterface
public interface ModificationProfilPersonnel {
    Compte modifier(IdentiteKeycloak identite, ProfilPersonnel modification, long version);
}

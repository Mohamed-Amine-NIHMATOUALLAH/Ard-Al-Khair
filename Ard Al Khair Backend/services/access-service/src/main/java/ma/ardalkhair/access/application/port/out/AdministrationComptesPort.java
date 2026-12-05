package ma.ardalkhair.access.application.port.out;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.access.domain.model.Compte;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;
import ma.ardalkhair.access.domain.model.Role;
import ma.ardalkhair.access.domain.model.StatutCompte;

public interface AdministrationComptesPort {
    Compte creer(UUID id, IdentiteKeycloak identite, Role role, Instant maintenant, UUID correlation);
    Compte changerStatut(IdentiteKeycloak acteur, UUID id, StatutCompte cible, Instant maintenant, UUID correlation);
    Compte changerRole(IdentiteKeycloak acteur, UUID id, Role cible, Instant maintenant, UUID correlation);
    Compte rechercher(UUID id);
    boolean autorise(IdentiteKeycloak acteur, ma.ardalkhair.access.domain.model.Droit droit);
}

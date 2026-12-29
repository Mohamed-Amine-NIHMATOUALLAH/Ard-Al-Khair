package ma.ardalkhair.access.repositories;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;

public interface AdministrationComptesPort {
    Compte creer(UUID id, IdentiteKeycloak identite, Role role, String nom, String prenom, Instant maintenant, UUID correlation);
    Compte changerStatut(IdentiteKeycloak acteur, UUID id, StatutCompte cible, Instant maintenant, UUID correlation);
    Compte changerRole(IdentiteKeycloak acteur, UUID id, Role cible, Instant maintenant, UUID correlation);
    Compte rechercher(UUID id);
    boolean autorise(IdentiteKeycloak acteur, ma.ardalkhair.access.entities.Droit droit);
}

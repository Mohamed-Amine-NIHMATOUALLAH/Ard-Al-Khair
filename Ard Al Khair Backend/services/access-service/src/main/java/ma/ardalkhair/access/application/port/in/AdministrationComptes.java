package ma.ardalkhair.access.application.port.in;

import java.util.UUID;
import ma.ardalkhair.access.domain.model.Compte;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;
import ma.ardalkhair.access.domain.model.Role;
import ma.ardalkhair.access.domain.model.StatutCompte;

public interface AdministrationComptes {
    Compte creerConseiller(IdentiteKeycloak acteur, DemandeCreation demande);
    Compte creerAdministrateur(IdentiteKeycloak acteur, DemandeCreation demande);
    Compte transitionner(IdentiteKeycloak acteur, UUID id, StatutCompte cible);
    Compte attribuerRole(IdentiteKeycloak acteur, UUID id, Role role);
    Compte retirerRole(IdentiteKeycloak acteur, UUID id);
    void revoquerSessions(IdentiteKeycloak acteur, UUID id);
    record DemandeCreation(String email, String nom, String prenom) { }
}

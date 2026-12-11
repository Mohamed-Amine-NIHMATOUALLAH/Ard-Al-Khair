package ma.ardalkhair.access.services;

import java.util.UUID;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;

public interface AdministrationComptes {
    Compte creerConseiller(IdentiteKeycloak acteur, DemandeCreation demande);
    Compte creerAdministrateur(IdentiteKeycloak acteur, DemandeCreation demande);
    Compte transitionner(IdentiteKeycloak acteur, UUID id, StatutCompte cible);
    Compte attribuerRole(IdentiteKeycloak acteur, UUID id, Role role);
    Compte retirerRole(IdentiteKeycloak acteur, UUID id);
    void revoquerSessions(IdentiteKeycloak acteur, UUID id);
    record DemandeCreation(String email, String nom, String prenom) { }
}

package ma.ardalkhair.access.services.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.services.AdministrationComptes;
import ma.ardalkhair.access.exceptions.CompteIntrouvable;
import ma.ardalkhair.access.repositories.AdministrationComptesPort;
import ma.ardalkhair.access.clients.IdentitesKeycloak;
import ma.ardalkhair.access.repositories.ReconciliationOutbox;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.Droit;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service deliberately remains non-final because Spring applies
 * transaction advice through a class-based proxy in the infrastructure
 * configuration. The domain and ports remain framework-independent.
 */
public class ServiceAdministrationComptes implements AdministrationComptes {
    private final AdministrationComptesPort comptes;
    private final IdentitesKeycloak keycloak;
    private final Clock clock;
    private final ReconciliationOutbox outbox;

    public ServiceAdministrationComptes(AdministrationComptesPort comptes, IdentitesKeycloak keycloak, Clock clock) {
        this(comptes, keycloak, clock, null);
    }
    public ServiceAdministrationComptes(AdministrationComptesPort comptes, IdentitesKeycloak keycloak, Clock clock, ReconciliationOutbox outbox) {
        this.comptes = comptes;
        this.keycloak = keycloak;
        this.clock = clock;
        this.outbox = outbox;
    }

    @Override @Transactional
    public Compte creerConseiller(IdentiteKeycloak acteur, DemandeCreation demande) {
        exiger(acteur, Droit.ACCOUNT_CREATE_ADVISOR);
        return creer(demande, Role.CONSEILLER_AGRICOLE);
    }

    @Override @Transactional
    public Compte creerAdministrateur(IdentiteKeycloak acteur, DemandeCreation demande) {
        exiger(acteur, Droit.ACCOUNT_CREATE_ADMIN);
        return creer(demande, Role.ADMINISTRATEUR);
    }

    private Compte creer(DemandeCreation demande, Role role) {
        if (demande == null || demande.email() == null || !demande.email().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalArgumentException("Adresse électronique invalide.");
        }
        var identite = keycloak.inviter(demande.email().strip().toLowerCase(), demande.nom(), demande.prenom(), role);
        var maintenant = Instant.now(clock);
        return comptes.creer(UUID.randomUUID(), identite, role, demande.nom(), demande.prenom(), maintenant, UUID.randomUUID());
    }

    @Override @Transactional
    public Compte transitionner(IdentiteKeycloak acteur, UUID id, StatutCompte cible) {
        var droit = switch (cible) {
            case ACTIF -> Droit.ACCOUNT_ACTIVATE;
            case BLOQUE -> Droit.ACCOUNT_BLOCK;
            case DESACTIVE -> Droit.ACCOUNT_DISABLE;
            case EN_ATTENTE -> throw new IllegalArgumentException("Transition administrative interdite.");
        };
        exiger(acteur, droit);
        var compte = comptes.rechercher(id);
        if (compte == null) throw new CompteIntrouvable();
        if (compte.identite().equals(acteur) && compte.role() == Role.ADMINISTRATEUR) {
            throw new AccesCompteRefuse();
        }
        if (compte.role() == Role.ADMINISTRATEUR && cible != StatutCompte.ACTIF
                && !keycloak.estOperationnelle(compte.identite().subject(), Role.ADMINISTRATEUR)) {
            throw new AccesCompteRefuse();
        }
        var maintenant = Instant.now(clock);
        var resultat = comptes.changerStatut(acteur, id, cible, maintenant, UUID.randomUUID());
        if (outbox != null) outbox.enqueue(cible == StatutCompte.ACTIF ? "ACTIVATE" : cible == StatutCompte.BLOQUE ? "BLOCK" : "DISABLE", resultat.id(), resultat.id().toString()+":"+cible, UUID.randomUUID(), maintenant);
        if (cible == StatutCompte.ACTIF) keycloak.activer(resultat.identite().subject());
        if (cible == StatutCompte.BLOQUE) { keycloak.bloquer(resultat.identite().subject()); keycloak.revoquerSessions(resultat.identite().subject()); }
        if (cible == StatutCompte.DESACTIVE) { keycloak.desactiver(resultat.identite().subject()); keycloak.revoquerSessions(resultat.identite().subject()); }
        return resultat;
    }

    @Override @Transactional
    public Compte attribuerRole(IdentiteKeycloak acteur, UUID id, Role role) {
        exiger(acteur, Droit.ROLE_ASSIGN);
        var cible = comptes.rechercher(id);
        if (cible == null) throw new CompteIntrouvable();
        if (cible.identite().equals(acteur)) throw new AccesCompteRefuse();
        var resultat = comptes.changerRole(acteur, id, role, Instant.now(clock), UUID.randomUUID());
        if (outbox != null) outbox.enqueue("ROLE_ASSIGN", resultat.id(), resultat.id()+":role:"+role, UUID.randomUUID(), Instant.now(clock));
        if (cible.role() != role) keycloak.retirerRole(resultat.identite().subject(), cible.role());
        keycloak.attribuerRole(resultat.identite().subject(), role);
        keycloak.revoquerSessions(resultat.identite().subject());
        return resultat;
    }

    @Override @Transactional
    public Compte retirerRole(IdentiteKeycloak acteur, UUID id) {
        exiger(acteur, Droit.ROLE_REVOKE);
        var cible = comptes.rechercher(id);
        if (cible == null) throw new CompteIntrouvable();
        if (cible.identite().equals(acteur)) throw new AccesCompteRefuse();
        var ancien = cible.role();
        if (ancien == Role.ADMINISTRATEUR && !keycloak.estOperationnelle(cible.identite().subject(), Role.ADMINISTRATEUR)) {
            throw new AccesCompteRefuse();
        }
        var resultat = comptes.changerRole(acteur, id, Role.AGRICULTEUR, Instant.now(clock), UUID.randomUUID());
        if (outbox != null) outbox.enqueue("ROLE_REVOKE:"+ancien.name(), resultat.id(), resultat.id()+":role:revoke:"+ancien, UUID.randomUUID(), Instant.now(clock));
        keycloak.retirerRole(resultat.identite().subject(), ancien);
        keycloak.attribuerRole(resultat.identite().subject(), Role.AGRICULTEUR);
        keycloak.revoquerSessions(resultat.identite().subject());
        return resultat;
    }

    @Override @Transactional
    public void revoquerSessions(IdentiteKeycloak acteur, UUID id) {
        exiger(acteur, Droit.SESSION_REVOKE_OTHER);
        var cible = comptes.rechercher(id);
        if (cible == null) throw new CompteIntrouvable();
        if (cible.identite().equals(acteur)) throw new AccesCompteRefuse();
        keycloak.revoquerSessions(cible.identite().subject());
        if (outbox != null) outbox.enqueue("REVOKE_SESSIONS", cible.id(), cible.id()+":sessions", UUID.randomUUID(), Instant.now(clock));
    }

    private void exiger(IdentiteKeycloak acteur, Droit droit) {
        if (!comptes.autorise(acteur, droit)) throw new AccesCompteRefuse();
    }
}

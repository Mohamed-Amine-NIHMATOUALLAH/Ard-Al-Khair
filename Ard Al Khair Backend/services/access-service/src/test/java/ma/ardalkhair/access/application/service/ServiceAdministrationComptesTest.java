package ma.ardalkhair.access.application.service;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import ma.ardalkhair.access.services.*;
import ma.ardalkhair.access.services.impl.ServiceAdministrationComptes;
import ma.ardalkhair.access.exceptions.*;
import ma.ardalkhair.access.clients.IdentitesKeycloak;
import ma.ardalkhair.access.repositories.*;
import ma.ardalkhair.access.entities.*;
import org.junit.jupiter.api.Test;

class ServiceAdministrationComptesTest {
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");
    private final IdentiteKeycloak adminId = new IdentiteKeycloak("issuer", "admin");
    private final FakeAccounts accounts = new FakeAccounts();
    private final FakeKeycloak keycloak = new FakeKeycloak();
    private final ServiceAdministrationComptes service = new ServiceAdministrationComptes(accounts, keycloak,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test void createsAdvisorWithServerRoleAndInvitation() {
        var result = service.creerConseiller(adminId, new AdministrationComptes.DemandeCreation("a@example.test", "Nom", "Prenom"));
        assertEquals(Role.CONSEILLER_AGRICOLE, result.role());
        assertEquals(StatutCompte.EN_ATTENTE, result.statut());
        assertEquals(Role.CONSEILLER_AGRICOLE, keycloak.invitedRole);
    }

    @Test void createsAdministratorWithServerRoleAndInvitation() {
        var result = service.creerAdministrateur(adminId, new AdministrationComptes.DemandeCreation("admin@example.test", "Admin", "Test"));
        assertEquals(Role.ADMINISTRATEUR, result.role());
        assertEquals(Role.ADMINISTRATEUR, keycloak.invitedRole);
    }

    @Test void rejectsInvalidEmailBeforeKeycloak() {
        assertThrows(IllegalArgumentException.class, () -> service.creerConseiller(adminId,
                new AdministrationComptes.DemandeCreation("bad", "n", "p")));
        assertNull(keycloak.invitedRole);
    }

    @Test void blocksAndRevokesSessions() {
        accounts.current = active(Role.CONSEILLER_AGRICOLE);
        var result = service.transitionner(adminId, accounts.current.id(), StatutCompte.BLOQUE);
        assertEquals(StatutCompte.BLOQUE, result.statut());
        assertTrue(keycloak.revoked);
    }

    @Test void activatesAndDisablesAccountThroughKeycloak() {
        accounts.current = new Compte(UUID.randomUUID(), new IdentiteKeycloak("issuer", "target"), Role.CONSEILLER_AGRICOLE, StatutCompte.BLOQUE, NOW, NOW);
        assertEquals(StatutCompte.ACTIF, service.transitionner(adminId, accounts.current.id(), StatutCompte.ACTIF).statut());
        assertEquals(StatutCompte.DESACTIVE, service.transitionner(adminId, accounts.current.id(), StatutCompte.DESACTIVE).statut());
        assertTrue(keycloak.disabled);
    }

    @Test void assignsAndRevokesRole() {
        accounts.current = active(Role.AGRICULTEUR);
        service.attribuerRole(adminId, accounts.current.id(), Role.CONSEILLER_AGRICOLE);
        assertEquals(Role.CONSEILLER_AGRICOLE, keycloak.assignedRole);
        assertEquals(Role.AGRICULTEUR, keycloak.removedRole);
        assertTrue(keycloak.revoked);
        service.retirerRole(adminId, accounts.current.id());
        assertEquals(Role.CONSEILLER_AGRICOLE, keycloak.removedRole);
    }

    @Test void revokesOtherSessions() {
        accounts.current = active(Role.CONSEILLER_AGRICOLE);
        service.revoquerSessions(adminId, accounts.current.id());
        assertTrue(keycloak.revoked);
    }

    @Test void rejectsUnauthorizedActor() {
        var other = new IdentiteKeycloak("issuer", "other");
        assertThrows(AccesCompteRefuse.class, () -> service.creerConseiller(other,
                new AdministrationComptes.DemandeCreation("x@example.test", "n", "p")));
    }

    @Test void rejectsPendingAdministrativeTransition() {
        assertThrows(IllegalArgumentException.class, () -> service.transitionner(adminId, UUID.randomUUID(), StatutCompte.EN_ATTENTE));
    }

    @Test void refusesAdministrativeSelfMutation() {
        accounts.current = new Compte(UUID.randomUUID(), adminId, Role.ADMINISTRATEUR, StatutCompte.ACTIF, NOW, NOW);
        assertThrows(AccesCompteRefuse.class, () -> service.transitionner(adminId, accounts.current.id(), StatutCompte.DESACTIVE));
    }

    private Compte active(Role role) { return new Compte(UUID.randomUUID(), new IdentiteKeycloak("issuer", "target"), role, StatutCompte.ACTIF, NOW, NOW); }

    private final class FakeAccounts implements AdministrationComptesPort {
        private Compte current;
        public Compte creer(UUID id, IdentiteKeycloak i, Role r, String n, String p, Instant t, UUID c) { current = new Compte(id, i, r, StatutCompte.EN_ATTENTE, t, t); return current; }
        public Compte changerStatut(IdentiteKeycloak a, UUID id, StatutCompte s, Instant t, UUID c) { current = current.changerStatut(s, t); return current; }
        public Compte changerRole(IdentiteKeycloak a, UUID id, Role r, Instant t, UUID c) { current = new Compte(current.id(), current.identite(), r, current.statut(), current.creeLe(), t); return current; }
        public Compte rechercher(UUID id) { return current; }
        public boolean autorise(IdentiteKeycloak a, Droit d) { return a.equals(adminId); }
    }
    private static final class FakeKeycloak implements IdentitesKeycloak {
        private Role invitedRole; private Role assignedRole; private Role removedRole; private boolean revoked; private boolean disabled;
        public IdentiteKeycloak inviter(String e, String n, String p, Role r) { invitedRole = r; return new IdentiteKeycloak("issuer", "new"); }
        public void activer(String s) { } public void bloquer(String s) { } public void desactiver(String s) { disabled = true; }
        public void revoquerSessions(String s) { revoked = true; } public void attribuerRole(String s, Role r) { assignedRole = r; }
        public void retirerRole(String s, Role r) { removedRole = r; } public List<String> sessions(String s) { return List.of(); }
        public void revoquerSession(String s, String id) { }
        public boolean estOperationnelle(String s, Role r) { return true; }
    }
}

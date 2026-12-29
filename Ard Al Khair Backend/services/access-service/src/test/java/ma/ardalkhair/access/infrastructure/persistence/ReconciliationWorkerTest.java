package ma.ardalkhair.access.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.*;
import ma.ardalkhair.access.clients.IdentitesKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.StatutCompte;
import ma.ardalkhair.access.entities.OutboxOperationEntity;
import ma.ardalkhair.access.entities.CompteEntity;
import ma.ardalkhair.access.repositories.CompteRepository;
import ma.ardalkhair.access.repositories.OutboxOperationRepository;
import ma.ardalkhair.access.schedulers.ReconciliationWorker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReconciliationWorkerTest {
    private final Instant now = Instant.parse("2026-12-05T10:00:00Z");
    private OutboxOperationRepository operations;
    private CompteRepository accounts;
    private IdentitesKeycloak keycloak;
    private ReconciliationWorker worker;
    private UUID accountId;

    @BeforeEach void setUp() throws Exception {
        operations = mock(OutboxOperationRepository.class); accounts = mock(CompteRepository.class); keycloak = mock(IdentitesKeycloak.class);
        worker = new ReconciliationWorker(operations, accounts, keycloak);
        accountId = UUID.randomUUID();
        when(accounts.findById(accountId)).thenReturn(Optional.of(account(accountId, Role.CONSEILLER_AGRICOLE)));
        when(operations.claimable(any(), eq(20))).thenReturn(new ArrayList<>());
    }

    @Test void completesActivationAndRecoversStaleOperations() throws Exception {
        var operation = operation("ACTIVATE", 0); when(operations.claimable(any(), eq(20))).thenReturn(List.of(operation));
        worker.process();
        assertEquals(OutboxOperationEntity.Status.COMPLETED, operation.status); verify(keycloak).activer("subject"); verify(operations).recoverStale(any(), any()); verify(operations).save(operation);
    }

    @Test void retriesTemporaryFailureWithBackoff() throws Exception {
        var operation = operation("BLOCK", 0); when(operations.claimable(any(), eq(20))).thenReturn(List.of(operation)); doThrow(new RuntimeException("temporary")).when(keycloak).bloquer("subject");
        worker.process();
        assertEquals(OutboxOperationEntity.Status.PENDING, operation.status); assertNotNull(operation.nextAttemptAt); assertEquals(1, operation.attempts); verify(operations).save(operation);
    }

    @Test void marksExhaustedOperationDeadAndRedactsSecrets() throws Exception {
        var operation = operation("DISABLE", 7); when(operations.claimable(any(), eq(20))).thenReturn(List.of(operation)); doThrow(new RuntimeException("secret=hidden")).when(keycloak).desactiver("subject");
        worker.process();
        assertEquals(OutboxOperationEntity.Status.DEAD, operation.status); assertTrue(operation.lastError.contains("[redacted]")); assertFalse(operation.lastError.contains("hidden"));
    }

    @Test void processesRoleRevokeAndIsIdempotentWhenNoClaimableOperations() throws Exception {
        var operation = operation("ROLE_REVOKE:CONSEILLER_AGRICOLE", 0); when(operations.claimable(any(), eq(20))).thenReturn(List.of(operation), List.of());
        worker.process(); assertEquals(OutboxOperationEntity.Status.COMPLETED, operation.status); verify(keycloak).retirerRole("subject", Role.CONSEILLER_AGRICOLE); worker.process(); verify(keycloak, times(1)).retirerRole("subject", Role.CONSEILLER_AGRICOLE);
    }

    @Test void unknownOperationBecomesRetryable() throws Exception {
        var operation = operation("UNKNOWN", 0); when(operations.claimable(any(), eq(20))).thenReturn(List.of(operation)); worker.process(); assertEquals(OutboxOperationEntity.Status.PENDING, operation.status); assertTrue(operation.lastError.contains("Type d'opération inconnu"));
    }

    private OutboxOperationEntity operation(String type, int attempts) throws Exception { var e=OutboxOperationEntity.pending(type, accountId, UUID.randomUUID().toString(), UUID.randomUUID(), now); e.attempts=attempts; set(e,"nextAttemptAt",now); return e; }
    private CompteEntity account(UUID id, Role role) throws Exception { var e=new CompteEntity(); set(e,"id",id); set(e,"issuer","issuer"); set(e,"keycloakId","subject"); set(e,"role",role); set(e,"statut",StatutCompte.ACTIF); set(e,"createdAt",now); set(e,"updatedAt",now); return e; }
    private static void set(Object target, String field, Object value) throws Exception { Field f=target.getClass().getDeclaredField(field); f.setAccessible(true); f.set(target,value); }
}

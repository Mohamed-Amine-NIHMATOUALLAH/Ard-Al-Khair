package ma.ardalkhair.access.schedulers;

import java.time.Clock;
import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.transaction.annotation.Transactional;
import ma.ardalkhair.access.clients.IdentitesKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.repositories.OutboxOperationRepository;
import ma.ardalkhair.access.repositories.CompteRepository;
import ma.ardalkhair.access.entities.OutboxOperationEntity;

@Component
@ConditionalOnBean(IdentitesKeycloak.class)
public class ReconciliationWorker {
    private static final int MAX_ATTEMPTS = 8;
    private final OutboxOperationRepository operations;
    private final CompteRepository accounts;
    private final IdentitesKeycloak keycloak;
    private final Clock clock = Clock.systemUTC();
    public ReconciliationWorker(OutboxOperationRepository operations, CompteRepository accounts, IdentitesKeycloak keycloak) {
        this.operations=operations; this.accounts=accounts; this.keycloak=keycloak;
    }
    @Scheduled(fixedDelayString="${ACCESS_OUTBOX_DELAY_MS:5000}")
    @Transactional
    public void process() {
        var now=Instant.now(clock);
        operations.recoverStale(now, now.minusSeconds(300));
        for (var operation: operations.claimable(now, 20)) {
            operation.status=OutboxOperationEntity.Status.PROCESSING; operation.updatedAt=now; operation.attempts++;
            try {
                var account = operation.accountId == null ? null : accounts.findById(operation.accountId).orElse(null);
                if (account == null) throw new IllegalStateException("Compte absent pour opération persistée");
                var domain=account.versDomaine();
                var subject=domain.identite().subject();
                switch (operation.operationType) {
                    case "ACTIVATE" -> keycloak.activer(subject);
                    case "BLOCK" -> { keycloak.bloquer(subject); keycloak.revoquerSessions(subject); }
                    case "DISABLE" -> { keycloak.desactiver(subject); keycloak.revoquerSessions(subject); }
                    case "ROLE_ASSIGN" -> {
                        for (var previous : Role.values()) {
                            if (previous != domain.role()) keycloak.retirerRole(subject, previous);
                        }
                        keycloak.attribuerRole(subject, domain.role());
                        keycloak.revoquerSessions(subject);
                    }
                    case "REVOKE_SESSIONS" -> keycloak.revoquerSessions(subject);
                    default -> {
                        if (operation.operationType.startsWith("ROLE_REVOKE:")) {
                            keycloak.retirerRole(subject, Role.valueOf(operation.operationType.substring("ROLE_REVOKE:".length())));
                            keycloak.attribuerRole(subject, Role.AGRICULTEUR);
                            keycloak.revoquerSessions(subject);
                        }
                        else throw new IllegalArgumentException("Type d'opération inconnu");
                    }
                }
                operation.status=OutboxOperationEntity.Status.COMPLETED; operation.lastError=null;
            } catch (RuntimeException ex) {
                var message = ex.getMessage() == null ? "Échec fournisseur" : ex.getMessage().replaceAll("(?i)(secret|token|password)[^ ]*", "[redacted]");
                operation.lastError = message.substring(0, Math.min(512, message.length()));
                if (operation.attempts >= MAX_ATTEMPTS) operation.status=OutboxOperationEntity.Status.DEAD;
                else { operation.status=OutboxOperationEntity.Status.PENDING; operation.nextAttemptAt=now.plusSeconds(1L << Math.min(6, operation.attempts)); }
            }
            operation.updatedAt=now; operations.save(operation);
        }
    }
}

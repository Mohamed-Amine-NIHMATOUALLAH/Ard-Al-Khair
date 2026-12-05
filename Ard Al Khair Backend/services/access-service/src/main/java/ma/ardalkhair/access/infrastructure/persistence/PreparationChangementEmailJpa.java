package ma.ardalkhair.access.infrastructure.persistence;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import ma.ardalkhair.access.application.port.in.AccesCompteRefuse;
import ma.ardalkhair.access.application.port.in.PreparationChangementEmail;
import ma.ardalkhair.access.application.port.in.ReauthentificationRequise;
import ma.ardalkhair.access.domain.model.AuthentificationRecente;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class PreparationChangementEmailJpa implements PreparationChangementEmail {
    private final CompteRepository repository;

    PreparationChangementEmailJpa(CompteRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public UUID preparer(IdentiteKeycloak acteur, Instant authentifieLe, String emailActuel) {
        Instant maintenant = Clock.systemUTC().instant();
        if (!AuthentificationRecente.estValide(authentifieLe, maintenant)) {
            throw new ReauthentificationRequise();
        }
        UUID correlation = UUID.randomUUID();
        Instant expiration = maintenant.plus(Duration.ofMinutes(30));
        if (repository.auditDemandeEmailActif(acteur.issuer(), acteur.subject(), maintenant, expiration,
                correlation, emailActuel) == 0) {
            throw new AccesCompteRefuse();
        }
        return correlation;
    }
}

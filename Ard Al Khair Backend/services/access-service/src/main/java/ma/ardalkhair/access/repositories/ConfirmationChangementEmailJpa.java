package ma.ardalkhair.access.repositories;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.services.ConfirmationChangementEmail;
import ma.ardalkhair.access.exceptions.ConfirmationEmailEnConflit;
import ma.ardalkhair.access.exceptions.ReauthentificationRequise;
import ma.ardalkhair.access.entities.AuthentificationRecente;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ma.ardalkhair.access.entities.CompteEntity;

@Repository
public class ConfirmationChangementEmailJpa implements ConfirmationChangementEmail {
    private final CompteRepository repository;

    public ConfirmationChangementEmailJpa(CompteRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long confirmer(IdentiteKeycloak identite, UUID correlation, long version,
                          String email, Instant emissionJeton, Instant authentifieLe) {
        Instant maintenant = Clock.systemUTC().instant();
        if (!AuthentificationRecente.estValide(authentifieLe, maintenant)) {
            throw new ReauthentificationRequise();
        }
        try {
            repository.confirmOwnEmail(identite.issuer(), identite.subject(), correlation, version,
                    email, emissionJeton, maintenant);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new ConfirmationEmailEnConflit();
            }
            throw exception;
        }
        var compte = repository.findByIssuerAndKeycloakId(identite.issuer(), identite.subject())
                .map(CompteEntity::versDomaine).filter(Compte::estActif)
                .orElseThrow(AccesCompteRefuse::new);
        if (!repository.emailConfirmationRecorded(compte.id(), correlation)) {
            throw new ConfirmationEmailEnConflit();
        }
        return compte.version();
    }
}

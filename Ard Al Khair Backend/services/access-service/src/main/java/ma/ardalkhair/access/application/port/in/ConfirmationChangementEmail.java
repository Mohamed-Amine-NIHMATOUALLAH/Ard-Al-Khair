package ma.ardalkhair.access.application.port.in;

import java.time.Instant;
import java.util.UUID;

import ma.ardalkhair.access.domain.model.IdentiteKeycloak;

public interface ConfirmationChangementEmail {
    long confirmer(IdentiteKeycloak identite, UUID correlation, long version,
                   String emailConfirme, Instant emissionJeton, Instant authentifieLe);
}

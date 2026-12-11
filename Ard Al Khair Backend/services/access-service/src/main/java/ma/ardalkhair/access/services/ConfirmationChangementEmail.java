package ma.ardalkhair.access.services;

import java.time.Instant;
import java.util.UUID;

import ma.ardalkhair.access.entities.IdentiteKeycloak;

public interface ConfirmationChangementEmail {
    long confirmer(IdentiteKeycloak identite, UUID correlation, long version,
                   String emailConfirme, Instant emissionJeton, Instant authentifieLe);
}

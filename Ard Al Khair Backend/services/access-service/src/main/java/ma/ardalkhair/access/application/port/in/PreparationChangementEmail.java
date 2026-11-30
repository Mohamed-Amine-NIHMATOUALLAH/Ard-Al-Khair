package ma.ardalkhair.access.application.port.in;

import java.time.Instant;
import java.util.UUID;

import ma.ardalkhair.access.domain.model.IdentiteKeycloak;

public interface PreparationChangementEmail {
    UUID preparer(IdentiteKeycloak acteur, Instant authentifieLe, String emailActuel);
}

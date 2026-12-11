package ma.ardalkhair.access.services;

import java.time.Instant;
import java.util.UUID;

import ma.ardalkhair.access.entities.IdentiteKeycloak;

public interface PreparationChangementEmail {
    UUID preparer(IdentiteKeycloak acteur, Instant authentifieLe, String emailActuel);
}

package ma.ardalkhair.sensor.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Capteur(UUID id, String proprietaire, UUID parcelleId, String nom, String type, String unite,
                      boolean actif, Instant creeLe, Instant modifieLe, long version) {
    public Capteur {
        if (id == null || proprietaire == null || proprietaire.isBlank() || parcelleId == null
                || nom == null || nom.isBlank() || type == null || type.isBlank()
                || unite == null || unite.isBlank() || creeLe == null || modifieLe == null) {
            throw new IllegalArgumentException("Données de capteur invalides.");
        }
    }
}

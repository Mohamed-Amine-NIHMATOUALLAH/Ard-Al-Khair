package ma.ardalkhair.parcel.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Parcelle(UUID id, String proprietaire, String nom, BigDecimal superficieHectares,
                       String localisation, BigDecimal latitude, BigDecimal longitude,
                       Instant creeLe, Instant modifieLe, long version) {
    public Parcelle {
        if (id == null || proprietaire == null || proprietaire.isBlank() || nom == null || nom.isBlank()
                || superficieHectares == null || superficieHectares.signum() <= 0
                || localisation == null || localisation.isBlank() || creeLe == null || modifieLe == null) {
            throw new IllegalArgumentException("Données de parcelle invalides.");
        }
        if ((latitude == null) != (longitude == null)
                || (latitude != null && (latitude.compareTo(BigDecimal.valueOf(-90)) < 0
                || latitude.compareTo(BigDecimal.valueOf(90)) > 0))
                || (longitude != null && (longitude.compareTo(BigDecimal.valueOf(-180)) < 0
                || longitude.compareTo(BigDecimal.valueOf(180)) > 0))) {
            throw new IllegalArgumentException("Coordonnées géographiques invalides.");
        }
    }
}

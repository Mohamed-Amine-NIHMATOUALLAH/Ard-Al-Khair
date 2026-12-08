package ma.ardalkhair.sensor.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Mesure(UUID id, UUID capteurId, BigDecimal valeur, Instant mesureeLe, Instant creeeLe) {
    public Mesure {
        if (id == null || capteurId == null || valeur == null || mesureeLe == null || creeeLe == null) {
            throw new IllegalArgumentException("Données de mesure invalides.");
        }
    }
}

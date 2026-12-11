package ma.ardalkhair.sensor.dtos.response;

import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.sensor.entities.CapteurEntity;

public record SensorResponse(UUID id, UUID parcelleId, String nom, String type, String unite, boolean actif,
        Instant creeLe, Instant modifieLe, long version) {
    public static SensorResponse depuis(CapteurEntity c) {
        return new SensorResponse(c.getId(), c.getParcelleId(), c.getNom(), c.getType(), c.getUnite(),
                c.isActif(), c.getCreeLe(), c.getModifieLe(), c.getVersion());
    }
}

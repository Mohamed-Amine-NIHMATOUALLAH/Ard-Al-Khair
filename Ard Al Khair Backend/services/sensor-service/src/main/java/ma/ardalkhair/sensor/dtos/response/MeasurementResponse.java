package ma.ardalkhair.sensor.dtos.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import ma.ardalkhair.sensor.entities.MesureEntity;

public record MeasurementResponse(UUID id, UUID capteurId, BigDecimal valeur, Instant mesureeLe, Instant creeeLe) {
    public static MeasurementResponse depuis(MesureEntity m) {
        return new MeasurementResponse(m.getId(), m.getCapteurId(), m.getValeur(), m.getMesureeLe(), m.getCreeeLe());
    }
}

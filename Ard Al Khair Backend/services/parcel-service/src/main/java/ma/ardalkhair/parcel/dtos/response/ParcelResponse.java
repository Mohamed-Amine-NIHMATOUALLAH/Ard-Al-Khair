package ma.ardalkhair.parcel.dtos.response;

import ma.ardalkhair.parcel.entities.ParcelleEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ParcelResponse(UUID id, String nom, BigDecimal superficieHectares, String localisation,
        BigDecimal latitude, BigDecimal longitude, Instant creeLe, Instant modifieLe, long version) {

    public static ParcelResponse depuis(ParcelleEntity e) {
        return new ParcelResponse(e.getId(), e.getName(), e.getSuperficie(), e.getLocalisation(),
                e.getLatitude(), e.getLongitude(), e.getCreeLe(), e.getModifieLe(), e.getVersion());
    }
}

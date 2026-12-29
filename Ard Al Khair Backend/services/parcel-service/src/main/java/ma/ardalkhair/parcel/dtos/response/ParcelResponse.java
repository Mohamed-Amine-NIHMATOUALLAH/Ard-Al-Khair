package ma.ardalkhair.parcel.dtos.response;

import ma.ardalkhair.parcel.entities.ParcelleEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ParcelResponse(
    UUID id,
    String nom,
    BigDecimal superficieHectares,
    String localisation,
    BigDecimal latitude,
    BigDecimal longitude,
    Instant creeLe,
    Instant modifieLe,
    long version,
    // Données agronomiques
    String cropType,
    String growthStage,
    String soilType,
    BigDecimal fieldCapacityM3M3,
    BigDecimal permanentWiltingPointM3M3,
    BigDecimal rootDepthM,
    BigDecimal depletionFraction,
    BigDecimal cropCoefficient,
    String irrigationMethod,
    BigDecimal irrigationEfficiency,
    BigDecimal flowRateM3H,
    String irrigationConstraintsJson,
    boolean agronomicDataComplete,
    Instant agronomicDataUpdatedAt
) {

    public static ParcelResponse depuis(ParcelleEntity e) {
        return new ParcelResponse(
            e.getId(),
            e.getName(),
            e.getSuperficie(),
            e.getLocalisation(),
            e.getLatitude(),
            e.getLongitude(),
            e.getCreeLe(),
            e.getModifieLe(),
            e.getVersion(),
            e.getCropType(),
            e.getGrowthStage(),
            e.getSoilType(),
            e.getFieldCapacityM3M3(),
            e.getPermanentWiltingPointM3M3(),
            e.getRootDepthM(),
            e.getDepletionFraction(),
            e.getCropCoefficient(),
            e.getIrrigationMethod(),
            e.getIrrigationEfficiency(),
            e.getFlowRateM3H(),
            e.getIrrigationConstraintsJson(),
            e.isAgronomicDataComplete(),
            e.getAgronomicDataUpdatedAt()
        );
    }
}

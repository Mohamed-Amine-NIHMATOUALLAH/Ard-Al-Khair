package ma.ardalkhair.parcel.dtos.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * DTO pour mise à jour des caractéristiques agronomiques d'une parcelle.
 * Une fiche peut être complétée progressivement. Le modèle vérifie séparément si les données sont suffisantes.
 */
public record UpdateParcelAgronomyRequest(
    @Size(max = 64, message = "Le type de culture ne peut pas dépasser 64 caractères")
    String cropType,

    @Size(max = 32, message = "Le stade de croissance ne peut pas dépasser 32 caractères")
    String growthStage,

    @Size(max = 32, message = "Le type de sol ne peut pas dépasser 32 caractères")
    String soilType,

    @DecimalMin(value = "0.0", message = "La capacité au champ doit être >= 0")
    @DecimalMax(value = "1.0", message = "La capacité au champ doit être <= 1")
    BigDecimal fieldCapacityM3M3,

    @DecimalMin(value = "0.0", message = "Le point de flétrissement doit être >= 0")
    @DecimalMax(value = "1.0", message = "Le point de flétrissement doit être <= 1")
    BigDecimal permanentWiltingPointM3M3,

    @DecimalMin(value = "0.01", message = "La profondeur racinaire doit être > 0")
    BigDecimal rootDepthM,

    @DecimalMin(value = "0.0", message = "La fraction de déplétion doit être >= 0")
    @DecimalMax(value = "1.0", message = "La fraction de déplétion doit être <= 1")
    BigDecimal depletionFraction,

    @DecimalMin(value = "0.01", message = "Le coefficient cultural doit être > 0")
    BigDecimal cropCoefficient,

    @Size(max = 32, message = "La méthode d'irrigation ne peut pas dépasser 32 caractères")
    String irrigationMethod,

    @DecimalMin(value = "0.0", message = "L'efficience d'irrigation doit être >= 0")
    @DecimalMax(value = "1.0", message = "L'efficience d'irrigation doit être <= 1")
    BigDecimal irrigationEfficiency,

    @DecimalMin(value = "0.01", message = "Le débit doit être > 0")
    BigDecimal flowRateM3H,

    String irrigationConstraintsJson
) {
    @AssertTrue(message = "Le point de flétrissement permanent doit être inférieur à la capacité au champ")
    public boolean isWiltingPointBelowFieldCapacity() {
        return fieldCapacityM3M3 == null || permanentWiltingPointM3M3 == null
                || permanentWiltingPointM3M3.compareTo(fieldCapacityM3M3) < 0;
    }
}

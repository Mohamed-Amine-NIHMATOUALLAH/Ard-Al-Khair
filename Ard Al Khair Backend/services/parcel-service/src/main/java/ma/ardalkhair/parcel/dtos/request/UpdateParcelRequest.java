package ma.ardalkhair.parcel.dtos.request;

import java.math.BigDecimal;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record UpdateParcelRequest(@NotBlank @Size(max = 120) String nom,
        @NotNull @Positive @Digits(integer = 8, fraction = 4) BigDecimal superficieHectares,
        @NotBlank @Size(max = 160) String localisation,
        @DecimalMin("-90.0") @DecimalMax("90.0") @Digits(integer = 3, fraction = 6) BigDecimal latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") @Digits(integer = 3, fraction = 6) BigDecimal longitude,
        @NotNull @PositiveOrZero Long version) {
    @AssertTrue(message = "Latitude et longitude doivent être fournies ensemble.")
    public boolean isCoordinatePairValid() { return (latitude == null) == (longitude == null); }
}

package ma.ardalkhair.parcel.entities;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** Scénarios métier de SoilAnalysis. Préservés depuis l'ancien test. */
class SoilAnalysisTest {

    private SoilAnalysis sample(Integer sand, Integer silt, Integer clay, Integer ph,
                                 Integer capacity, Integer wilting) {
        return new SoilAnalysis(SoilAnalysis.Texture.UNKNOWN, SoilAnalysis.Drainage.UNKNOWN,
                SoilAnalysis.Origin.USER, null, null,
                decimal(sand), decimal(silt), decimal(clay), decimal(ph), null, null, null,
                decimal(capacity), decimal(wilting), null);
    }

    private BigDecimal decimal(Integer n) { return n == null ? null : BigDecimal.valueOf(n); }

    @Test void distinguishesUnknownFromZero() {
        var s = sample(0, null, null, null, null, null);
        assertNull(s.ph());
        assertEquals(BigDecimal.ZERO, s.sand());
    }

    @Test void rejectsOverfullPartialTexture() {
        assertThrows(IllegalArgumentException.class, () -> sample(70, null, 40, null, null, null));
    }

    @Test void rejectsIncompleteTotal() {
        assertThrows(IllegalArgumentException.class, () -> sample(20, 30, 40, null, null, null));
    }

    @Test void acceptsMeasuredTexture() {
        assertDoesNotThrow(() -> sample(20, 30, 50, 7, 30, 15));
    }

    @Test void rejectsInvertedRetention() {
        assertThrows(IllegalArgumentException.class, () -> sample(null, null, null, 7, 10, 20));
    }

    @Test void rejectsInvalidPh() {
        assertThrows(IllegalArgumentException.class, () -> sample(null, null, null, 15, null, null));
    }
}

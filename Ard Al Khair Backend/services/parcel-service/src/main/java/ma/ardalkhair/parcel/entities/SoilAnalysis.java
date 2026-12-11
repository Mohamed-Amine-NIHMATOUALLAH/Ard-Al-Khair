package ma.ardalkhair.parcel.entities;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** Objet métier analyse de sol avec invariants. Measurements are optional. Percentages 0..100. */
public record SoilAnalysis(Texture texture, Drainage drainage, Origin origin, LocalDate date, String method,
        BigDecimal sand, BigDecimal silt, BigDecimal clay, BigDecimal ph, BigDecimal depth,
        BigDecimal organic, BigDecimal ec, BigDecimal capacity, BigDecimal wilting, BigDecimal density) {
    public enum Texture { UNKNOWN, SAND, SILT, CLAY, LOAM, SANDY_LOAM, CLAY_LOAM, SILTY_CLAY_LOAM }
    public enum Drainage { UNKNOWN, POOR, MODERATE, GOOD }
    public enum Origin { USER, LAB, ESTIMATE }

    public SoilAnalysis {
        Objects.requireNonNull(texture); Objects.requireNonNull(drainage); Objects.requireNonNull(origin);
        if (method != null && method.length() > 160) throw new IllegalArgumentException("method");
        bounded("sand",sand,100); bounded("silt",silt,100); bounded("clay",clay,100);
        bounded("ph",ph,14); bounded("organic",organic,100); bounded("capacity",capacity,100);
        bounded("wilting",wilting,100); bounded("ec",ec,null);
        positive("depth",depth); positive("density",density);
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal fraction : new BigDecimal[]{sand,silt,clay}) if (fraction != null) sum = sum.add(fraction);
        if (sum.compareTo(new BigDecimal("100.01")) > 0 || sand != null && silt != null && clay != null
                && sum.compareTo(new BigDecimal("99.99")) < 0) throw new IllegalArgumentException("texture fractions");
        if (capacity != null && wilting != null && capacity.compareTo(wilting) < 0)
            throw new IllegalArgumentException("wilting");
    }

    private static void bounded(String key, BigDecimal value, Integer max) {
        if (value != null && (value.signum() < 0 || max != null && value.compareTo(BigDecimal.valueOf(max)) > 0))
            throw new IllegalArgumentException(key);
    }

    private static void positive(String key, BigDecimal value) {
        if (value != null && value.signum() <= 0) throw new IllegalArgumentException(key);
    }
}

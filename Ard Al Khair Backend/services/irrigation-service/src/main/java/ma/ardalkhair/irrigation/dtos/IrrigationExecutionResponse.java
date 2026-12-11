package ma.ardalkhair.irrigation.dtos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record IrrigationExecutionResponse(
        UUID id,
        UUID parcelId,
        UUID planId,
        Instant executedAt,
        BigDecimal netDoseMm,
        BigDecimal grossDoseMm,
        BigDecimal volumeM3,
        BigDecimal durationMinutes,
        String method,
        String notes,
        String recordedBy,
        Instant createdAt) { }

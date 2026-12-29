package ma.ardalkhair.dashboard.dtos.response;

import java.math.BigDecimal;

public record DashboardStatsResponse(
        int totalParcelles,
        BigDecimal surfaceTotale,
        int totalCapteurs,
        long capteursActifs
) {}

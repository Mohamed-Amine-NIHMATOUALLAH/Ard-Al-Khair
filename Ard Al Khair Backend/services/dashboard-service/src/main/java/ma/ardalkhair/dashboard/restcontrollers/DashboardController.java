package ma.ardalkhair.dashboard.restcontrollers;

import ma.ardalkhair.dashboard.dtos.response.DashboardStatsResponse;
import ma.ardalkhair.dashboard.services.DashboardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {
    private final DashboardService service;
    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/stats")
    public DashboardStatsResponse getStats(@AuthenticationPrincipal Jwt jwt) {
        return service.getStats(jwt.getTokenValue());
    }
}

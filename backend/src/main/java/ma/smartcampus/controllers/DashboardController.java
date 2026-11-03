package ma.smartcampus.controllers;

import ma.smartcampus.dto.DashboardResponse;
import ma.smartcampus.security.UserPrincipal;
import ma.smartcampus.service.DashboardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping
    public DashboardResponse summary(@AuthenticationPrincipal UserPrincipal principal) {
        boolean admin = principal.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));

        return dashboard.summary(principal.getId(), admin);
    }
}

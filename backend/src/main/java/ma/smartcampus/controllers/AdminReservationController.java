package ma.smartcampus.controllers;

import java.util.List;
import ma.smartcampus.dto.ReservationResponse;
import ma.smartcampus.service.ReservationService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/reservations")
public class AdminReservationController {
    private final ReservationService service;

    public AdminReservationController(ReservationService service) {
        this.service = service;
    }

    @GetMapping("/pending")
    public List<ReservationResponse> pending() {
        return service.pending();
    }

    @PostMapping("/{id}/approve")
    public ReservationResponse approve(@PathVariable Long id) {
        return service.decide(id, true);
    }

    @PostMapping("/{id}/reject")
    public ReservationResponse reject(@PathVariable Long id) {
        return service.decide(id, false);
    }
}

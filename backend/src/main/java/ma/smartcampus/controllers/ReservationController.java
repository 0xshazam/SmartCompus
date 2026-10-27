package ma.smartcampus.controllers;

import jakarta.validation.Valid;
import java.util.List;
import ma.smartcampus.dto.CreateReservationRequest;
import ma.smartcampus.dto.ReservationResponse;
import ma.smartcampus.security.UserPrincipal;
import ma.smartcampus.service.ReservationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> create(
            @Valid @RequestBody CreateReservationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(request, principal.getId()));
    }

    @GetMapping("/mine")
    public List<ReservationResponse> findMine(@AuthenticationPrincipal UserPrincipal principal) {
        return service.findMine(principal.getId());
    }

    @PostMapping("/{reservationId}/cancel")
    public ReservationResponse cancel(@PathVariable Long reservationId,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        return service.cancel(reservationId, principal.getId());
    }
}

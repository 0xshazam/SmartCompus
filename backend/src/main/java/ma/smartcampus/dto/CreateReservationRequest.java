package ma.smartcampus.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record CreateReservationRequest(
        @NotNull(message = "roomId est obligatoire") Long roomId,
        @NotNull(message = "startAt est obligatoire") Instant startAt,
        @NotNull(message = "endAt est obligatoire") Instant endAt) {
}

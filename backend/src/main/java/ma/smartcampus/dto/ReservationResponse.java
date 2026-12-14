package ma.smartcampus.dto;

import java.time.Instant;
import ma.smartcampus.entities.Reservation;
import ma.smartcampus.entities.ReservationStatus;

public record ReservationResponse(
        Long id,
        Long roomId,
        String roomName,
        String ownerEmail,
        Instant startAt,
        Instant endAt,
        ReservationStatus status) {

    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getRoom().getId(),
                reservation.getRoom().getName(),
                reservation.getOwner().getEmail(),
                reservation.getStartAt(),
                reservation.getEndAt(),
                reservation.getStatus());
    }
}

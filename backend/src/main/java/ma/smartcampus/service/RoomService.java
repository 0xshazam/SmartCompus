package ma.smartcampus.service;

import java.time.Instant;
import java.util.List;
import ma.smartcampus.dto.RoomResponse;
import ma.smartcampus.entities.ReservationStatus;
import ma.smartcampus.exception.InvalidRequestException;
import ma.smartcampus.repository.ReservationRepository;
import ma.smartcampus.repository.RoomRepository;
import org.springframework.stereotype.Service;

@Service
public class RoomService {
    private final RoomRepository rooms;
    private final ReservationRepository reservations;

    public RoomService(RoomRepository rooms, ReservationRepository reservations) {
        this.rooms = rooms;
        this.reservations = reservations;
    }

    public List<RoomResponse> catalogue(String name, Integer minCapacity) {
        if (minCapacity != null && minCapacity < 1) {
            throw new InvalidRequestException("minCapacity doit être un entier positif");
        }
        String cleaned = (name == null || name.isBlank()) ? null : name.trim();
        return rooms.search(cleaned, minCapacity).stream().map(RoomResponse::from).toList();
    }

    /** Salles actives sans réservation ACTIVE en conflit sur [startAt, endAt). */
    public List<RoomResponse> available(Instant startAt, Instant endAt) {
        if (startAt == null || endAt == null) {
            throw new InvalidRequestException("startAt et endAt sont obligatoires");
        }
        if (!startAt.isBefore(endAt)) {
            throw new InvalidRequestException("startAt doit être strictement avant endAt");
        }
        return rooms.search(null, null).stream()
                .filter(room -> reservations.countOverlapping(
                        room.getId(), ReservationStatus.ACTIVE, startAt, endAt) == 0)
                .map(RoomResponse::from)
                .toList();
    }
}
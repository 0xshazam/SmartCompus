package ma.smartcampus.service;

import java.time.Instant;
import java.util.List;
import ma.smartcampus.dto.RoomResponse;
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
        return rooms.search(cleanName(name, minCapacity), minCapacity).stream().map(RoomResponse::from).toList();
    }

    private String cleanName(String name, Integer minCapacity) {
        if (minCapacity != null && minCapacity < 1) {
            throw new InvalidRequestException("minCapacity doit être un entier positif");
        }
        return (name == null || name.isBlank()) ? null : name.trim();
    }

    /** Salles actives sans réservation confirmée ou demande en attente sur [startAt, endAt). */
    public List<RoomResponse> available(Instant startAt, Instant endAt, String name, Integer minCapacity) {
        if (startAt == null || endAt == null) {
            throw new InvalidRequestException("startAt et endAt sont obligatoires");
        }
        if (!startAt.isBefore(endAt)) {
            throw new InvalidRequestException("startAt doit être strictement avant endAt");
        }
        Instant now = Instant.now();
        if (!startAt.isAfter(now)) {
            throw new InvalidRequestException("Choisissez un créneau à venir.");
        }
        var occupied = reservations.occupiedRooms(now, startAt, endAt);
        return rooms.search(cleanName(name, minCapacity), minCapacity).stream()
                .filter(room -> !occupied.contains(room.getId()))
                .map(RoomResponse::from)
                .toList();
    }
}
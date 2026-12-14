package ma.smartcampus.service;

import java.time.Instant;
import java.util.List;
import ma.smartcampus.dto.CreateReservationRequest;
import ma.smartcampus.dto.ReservationResponse;
import ma.smartcampus.entities.Reservation;
import ma.smartcampus.entities.ReservationStatus;
import ma.smartcampus.entities.Room;
import ma.smartcampus.entities.Utilisateur;
import ma.smartcampus.exception.ForbiddenOperationException;
import ma.smartcampus.exception.InvalidRequestException;
import ma.smartcampus.exception.ReservationConflictException;
import ma.smartcampus.exception.ResourceNotFoundException;
import ma.smartcampus.repository.ReservationRepository;
import ma.smartcampus.repository.RoomRepository;
import ma.smartcampus.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {
    private final ReservationRepository reservations;
    private final RoomRepository rooms;
    private final UtilisateurRepository users;

    public ReservationService(ReservationRepository reservations,
                              RoomRepository rooms,
                              UtilisateurRepository users) {
        this.reservations = reservations;
        this.rooms = rooms;
        this.users = users;
    }

    @Transactional
    public ReservationResponse create(CreateReservationRequest request, Long ownerId) {
        if (!request.startAt().isBefore(request.endAt())) {
            throw new InvalidRequestException("startAt doit être strictement antérieur à endAt");
        }

        // Verrouiller avant toute lecture pour voir la dernière réservation validée sous MySQL.
        Room room = rooms.findByIdForUpdate(request.roomId())
                .filter(Room::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable ou inactive"));

        Instant now = Instant.now();
        if (!request.startAt().isAfter(now)) {
            throw new InvalidRequestException("Choisissez un créneau à venir.");
        }
        long conflicts = reservations.countOverlapping(
                room.getId(), now, request.startAt(), request.endAt());
        if (conflicts > 0) {
            throw new ReservationConflictException("La salle est déjà réservée sur ce créneau");
        }

        Utilisateur owner = users.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur authentifié introuvable"));
        Reservation reservation = new Reservation(room, owner, request.startAt(), request.endAt());
        return ReservationResponse.from(reservations.save(reservation));
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> findMine(Long ownerId) {
        if (!users.existsById(ownerId)) {
            throw new ResourceNotFoundException("Utilisateur authentifié introuvable");
        }
        return reservations.findByOwner_IdOrderByStartAtAsc(ownerId).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional
    public ReservationResponse cancel(Long reservationId, Long ownerId) {
        Reservation reservation = lock(reservationId);

        if (!reservation.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenOperationException("Vous ne pouvez annuler que vos propres réservations");
        }
        reservation.cancel();
        return ReservationResponse.from(reservation);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> pending() {
        return reservations.findByStatusAndStartAtAfterOrderByStartAtAsc(ReservationStatus.PENDING, Instant.now())
                .stream().map(ReservationResponse::from).toList();
    }

    @Transactional
    public ReservationResponse decide(Long reservationId, boolean approve) {
        Reservation reservation = lock(reservationId);
        reservation.decide(approve);
        return ReservationResponse.from(reservation);
    }

    private Reservation lock(Long id) {
        return reservations.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable"));
    }
}

package ma.smartcampus.entities;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import ma.smartcampus.exception.ReservationConflictException;

@Entity
@Table(name = "reservations", indexes = {
        @Index(name = "idx_reservation_room_status_period",
                columnList = "room_id,status,start_at,end_at"),
        @Index(name = "idx_reservation_owner_start",
                columnList = "owner_id,start_at")
})
public class Reservation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private Utilisateur owner;

    @Column(name = "start_at", nullable = false)
    private Instant startAt;

    @Column(name = "end_at", nullable = false)
    private Instant endAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    protected Reservation() {}

    public Reservation(Room room, Utilisateur owner, Instant startAt, Instant endAt) {
        this.room = room;
        this.owner = owner;
        this.startAt = startAt;
        this.endAt = endAt;
        boolean admin = owner.getRoles().stream().anyMatch(role -> role.getName() == RoleType.ADMIN);
        this.status = admin ? ReservationStatus.ACTIVE : ReservationStatus.PENDING;
    }

    public Long getId() { return id; }
    public Room getRoom() { return room; }
    public Utilisateur getOwner() { return owner; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public ReservationStatus getStatus() { return status; }

    private void requireUpcoming() {
        if (!startAt.isAfter(Instant.now())) {
            throw new ReservationConflictException("Le début du créneau est déjà passé.");
        }
    }

    public void decide(boolean approve) {
        if (status != ReservationStatus.PENDING) {
            throw new ReservationConflictException("Cette demande a déjà été traitée ou annulée.");
        }
        requireUpcoming();
        if (approve && !room.isActive()) {
            throw new ReservationConflictException("La salle est inactive.");
        }
        status = approve ? ReservationStatus.ACTIVE : ReservationStatus.REJECTED;
    }

    public void cancel() {
        if (status == ReservationStatus.CANCELLED) {
            throw new ReservationConflictException("La réservation est déjà annulée");
        }
        if (status == ReservationStatus.REJECTED) {
            throw new ReservationConflictException("Cette demande a déjà été refusée.");
        }
        requireUpcoming();
        this.status = ReservationStatus.CANCELLED;
    }
}

package ma.smartcampus.entities;

import jakarta.persistence.*;
import java.time.Instant;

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
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    protected Reservation() {}

    public Reservation(Room room, Utilisateur owner, Instant startAt, Instant endAt) {
        this.room = room;
        this.owner = owner;
        this.startAt = startAt;
        this.endAt = endAt;
        this.status = ReservationStatus.ACTIVE;
    }

    public Long getId() { return id; }
    public Room getRoom() { return room; }
    public Utilisateur getOwner() { return owner; }
    public Instant getStartAt() { return startAt; }
    public Instant getEndAt() { return endAt; }
    public ReservationStatus getStatus() { return status; }

    public void cancel() {
        this.status = ReservationStatus.CANCELLED;
    }
}

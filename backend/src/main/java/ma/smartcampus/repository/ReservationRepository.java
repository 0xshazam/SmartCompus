package ma.smartcampus.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.EntityGraph;
import java.util.List;
import ma.smartcampus.entities.Reservation;
import ma.smartcampus.entities.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"room", "owner"})
    List<Reservation> findByStatusAndStartAtAfterOrderByStartAtAsc(ReservationStatus status, Instant now);

    long countByStatusAndStartAtAfter(ReservationStatus status, Instant now);

    @EntityGraph(attributePaths = {"room", "owner"})
    List<Reservation> findByOwner_IdOrderByStartAtAsc(Long ownerId);

    long countByOwner_Id(Long ownerId);

    long countByRoom_IdAndStatus(Long roomId, ReservationStatus status);

    String OVERLAP = """
        from Reservation r
        where (r.status = ma.smartcampus.entities.ReservationStatus.ACTIVE
               or (r.status = ma.smartcampus.entities.ReservationStatus.PENDING and r.startAt > :now))
          and r.startAt < :endAt and r.endAt > :startAt
        """;

    @Query("select distinct r.room.id " + OVERLAP)
    Set<Long> occupiedRooms(@Param("now") Instant now,
                            @Param("startAt") Instant startAt,
                            @Param("endAt") Instant endAt);

    @Query("select count(r) " + OVERLAP + " and r.room.id = :roomId")
    long countOverlapping(@Param("roomId") Long roomId,
                          @Param("now") Instant now,
                          @Param("startAt") Instant startAt,
                          @Param("endAt") Instant endAt);
}

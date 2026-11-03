package ma.smartcampus.repository;

import java.time.Instant;
import java.util.List;
import ma.smartcampus.entities.Reservation;
import ma.smartcampus.entities.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByOwner_IdOrderByStartAtAsc(Long ownerId);

    long countByOwner_Id(Long ownerId);

    long countByRoom_IdAndStatus(Long roomId, ReservationStatus status);

    @Query("""
        select count(reservation)
        from Reservation reservation
        where reservation.room.id = :roomId
          and reservation.status = :status
          and reservation.startAt < :endAt
          and reservation.endAt > :startAt
        """)
    long countOverlapping(@Param("roomId") Long roomId,
                          @Param("status") ReservationStatus status,
                          @Param("startAt") Instant startAt,
                          @Param("endAt") Instant endAt);
}

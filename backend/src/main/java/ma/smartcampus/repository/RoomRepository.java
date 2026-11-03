package ma.smartcampus.repository;

import java.util.Optional;
import java.util.List;
import jakarta.persistence.LockModeType;
import ma.smartcampus.entities.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomRepository extends JpaRepository<Room, Long> {

    long countByActiveTrue();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select room from Room room where room.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        select r from Room r
        where r.active = true
          and (:name is null or lower(r.name) like lower(concat('%', :name, '%')))
          and (:minCapacity is null or r.capacity >= :minCapacity)
        order by r.name
        """)
    List<Room> search(@Param("name") String name, @Param("minCapacity") Integer minCapacity);
}

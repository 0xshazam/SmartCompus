package ma.smartcampus.repository;

import java.util.List;
import ma.smartcampus.entities.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomRepository extends JpaRepository<Room, Long> {

    @Query("""
        select r from Room r
        where r.active = true
          and (:name is null or lower(r.name) like lower(concat('%', :name, '%')))
          and (:minCapacity is null or r.capacity >= :minCapacity)
        order by r.name
        """)
    List<Room> search(@Param("name") String name, @Param("minCapacity") Integer minCapacity);
}
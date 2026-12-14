package ma.smartcampus.service;

import java.time.Instant;
import ma.smartcampus.entities.ReservationStatus;
import ma.smartcampus.dto.DashboardResponse;
import ma.smartcampus.entities.RoleType;
import ma.smartcampus.repository.ReservationRepository;
import ma.smartcampus.repository.RoomRepository;
import ma.smartcampus.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final RoomRepository rooms;
    private final ReservationRepository reservations;
    private final UtilisateurRepository users;

    public DashboardService(RoomRepository rooms,
                            ReservationRepository reservations,
                            UtilisateurRepository users) {
        this.rooms = rooms;
        this.reservations = reservations;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public DashboardResponse summary(Long ownerId, boolean admin) {
        return new DashboardResponse(
                rooms.countByActiveTrue(),
                reservations.countByOwner_Id(ownerId),
                admin ? reservations.countByStatusAndStartAtAfter(ReservationStatus.PENDING, Instant.now()) : null,
                admin ? users.countDistinctByRoles_Name(RoleType.ETUDIANT) : null,
                admin ? users.countDistinctByRoles_Name(RoleType.PROFESSEUR) : null
        );
    }
}

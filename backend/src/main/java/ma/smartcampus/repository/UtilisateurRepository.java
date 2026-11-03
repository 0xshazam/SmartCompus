package ma.smartcampus.repository;
import ma.smartcampus.entities.RoleType;
import ma.smartcampus.entities.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {
    Utilisateur findByEmail(String email);
    long countDistinctByRoles_Name(RoleType role);
}

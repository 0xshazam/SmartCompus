package ma.smartcampus.service;
import ma.smartcampus.repository.UtilisateurRepository;
import ma.smartcampus.entities.Utilisateur;
import ma.smartcampus.security.UserPrincipal;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
@Service
public class CustomUserDetailsService implements UserDetailsService {
    private final UtilisateurRepository users;
    public CustomUserDetailsService(UtilisateurRepository users) { this.users = users; }
    @Override public UserDetails loadUserByUsername(String email) {
        Utilisateur user = users.findByEmail(email);
        if (user == null) { throw new UsernameNotFoundException("Compte introuvable"); }
        return UserPrincipal.create(user);
    }
}

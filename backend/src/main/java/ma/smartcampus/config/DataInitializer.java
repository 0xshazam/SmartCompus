package ma.smartcampus.config;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import ma.smartcampus.entities.Role;
import ma.smartcampus.entities.RoleType;
import ma.smartcampus.entities.Utilisateur;
import ma.smartcampus.repository.RoleRepository;
import ma.smartcampus.repository.UtilisateurRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates local demo data after Hibernate has initialized the development schema. */
@Component
@Profile("dev")
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final Map<RoleType, String> ACCOUNTS = Map.of(
        RoleType.ADMIN, "admin@smartcompus.com",
        RoleType.PROFESSEUR, "professeur@smartcompus.com",
        RoleType.ETUDIANT, "etudiant@smartcompus.com");

    private final RoleRepository roles;
    private final UtilisateurRepository users;
    private final PasswordEncoder encoder;
    private final String password;

    public DataInitializer(RoleRepository roles, UtilisateurRepository users,
                           PasswordEncoder encoder,
                           @Value("${app.seed.password:}") String password) {
        this.roles = roles;
        this.users = users;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Validate before inserting anything; BCrypt accepts at most 72 bytes.
        boolean missingAccount = ACCOUNTS.values().stream()
            .anyMatch(email -> users.findByEmail(email) == null);
        if (missingAccount && (password.length() < 4
                || password.getBytes(StandardCharsets.UTF_8).length > 72
                || password.startsWith("replace-with-"))) {
            throw new IllegalStateException(
                "Set DEV_SEED_PASSWORD in the root .env (4 characters minimum, 72 UTF-8 bytes maximum)."
                + " Demo seeding can be disabled with DEV_SEED_ENABLED=false.");
        }

        int created = 0;
        for (RoleType type : RoleType.values()) {
            Role role = roles.findByName(type).orElseGet(() -> {
                Role newRole = new Role();
                newRole.setName(type);
                return roles.save(newRole);
            });
            String email = ACCOUNTS.get(type);
            if (users.findByEmail(email) != null) {
                continue; // Preserve passwords, activation state and roles of existing accounts.
            }
            Utilisateur user = new Utilisateur();
            user.setName(type.name());
            user.setPrenom("Demo");
            user.setEmail(email);
            user.setPassword(encoder.encode(password));
            user.setActif(true);
            user.setRoles(new HashSet<>(Set.of(role)));
            users.save(user);
            created++;
        }
        log.info("Development seed ready: {} demo accounts created; existing accounts preserved.", created);
    }
}

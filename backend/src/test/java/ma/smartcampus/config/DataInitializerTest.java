package ma.smartcampus.config;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import ma.smartcampus.entities.RoleType;
import ma.smartcampus.entities.Utilisateur;
import ma.smartcampus.repository.RoleRepository;
import ma.smartcampus.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


@SpringBootTest(properties = {
    "spring.config.import=",
    "spring.datasource.url=jdbc:h2:mem:seed-test;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "app.jwt.secret=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    "app.seed.enabled=true", "app.seed.password=1234"
})
@ActiveProfiles("dev")
@Transactional
class DataInitializerTest {
    @Autowired DataInitializer initializer;
    @Autowired RoleRepository roles;
    @Autowired UtilisateurRepository users;
    @Autowired PasswordEncoder encoder;

    @Test
    void startupCreatesRolesAndActiveAccountsWithHashedPasswords() {
        assertThat(roles.count()).isEqualTo(3);
        assertThat(users.count()).isEqualTo(3);
        Map<String, RoleType> expected = Map.of(
            "admin@smartcompus.com", RoleType.ADMIN,
            "professeur@smartcompus.com", RoleType.PROFESSEUR,
            "etudiant@smartcompus.com", RoleType.ETUDIANT);
        expected.forEach((email, type) -> {
            Utilisateur user = users.findByEmail(email);
            assertThat(user.isActif()).isTrue();
            assertThat(user.getRoles()).extracting(role -> role.getName()).containsExactly(type);
            assertThat(user.getPassword()).isNotEqualTo("1234");
            assertThat(encoder.matches("1234", user.getPassword())).isTrue();
        });
    }

    @Test
    void rerunPreservesChangesAndRecreatesOnlyMissingAccounts() {
        Utilisateur admin = users.findByEmail("admin@smartcompus.com");
        Long id = admin.getId();
        String changedPassword = encoder.encode("ChangedPassword-2026");
        admin.setPassword(changedPassword);
        admin.setActif(false);
        admin.setRoles(new HashSet<>(Set.of(roles.findByName(RoleType.ETUDIANT).orElseThrow())));
        users.saveAndFlush(admin);
        users.delete(users.findByEmail("professeur@smartcompus.com"));
        users.flush();

        initializer.run(new DefaultApplicationArguments());
        initializer.run(new DefaultApplicationArguments());

        assertThat(roles.count()).isEqualTo(3);
        assertThat(users.count()).isEqualTo(3);
        Utilisateur preserved = users.findByEmail("admin@smartcompus.com");
        assertThat(preserved.getId()).isEqualTo(id);
        assertThat(preserved.getPassword()).isEqualTo(changedPassword);
        assertThat(preserved.isActif()).isFalse();
        assertThat(preserved.getRoles()).extracting(role -> role.getName()).containsExactly(RoleType.ETUDIANT);
        assertThat(users.findByEmail("professeur@smartcompus.com").isActif()).isTrue();
    }

    @Test
    void missingPasswordFailsBeforeCreatingData() {
        users.deleteAll();
        users.flush();
        roles.deleteAll();
        roles.flush();
        DataInitializer invalid = new DataInitializer(roles, users, encoder, "");
        assertThatThrownBy(() -> invalid.run(new DefaultApplicationArguments()))
            .isInstanceOf(IllegalStateException.class).hasMessageContaining("DEV_SEED_PASSWORD");
        assertThat(users.count()).isZero();
        assertThat(roles.count()).isZero();
    }

    @Test
    void initializerIsAbsentOutsideDevAndWhenDisabled() {
        new ApplicationContextRunner().withUserConfiguration(DataInitializer.class)
            .withPropertyValues("spring.profiles.active=prod", "app.seed.enabled=true")
            .run(context -> assertThat(context).doesNotHaveBean(DataInitializer.class));
        new ApplicationContextRunner().withUserConfiguration(DataInitializer.class)
            .withPropertyValues("spring.profiles.active=dev", "app.seed.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(DataInitializer.class));
    }
}

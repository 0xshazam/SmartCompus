package ma.smartcampus.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:smartcampus-auth-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
        "app.seed.enabled=true",
        "app.seed.password=1234"
})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AuthControllerTest {

    private static final String PASSWORD = "1234";
    private static final String STUDENT = "etudiant@smartcompus.com";
    private static final String TEACHER = "professeur@smartcompus.com";
    private static final String ADMIN = "admin@smartcompus.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    /** Connexion via POST /api/auth/login, renvoie le jeton JWT. */
    private String login(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private String bearer(String email) throws Exception {
        return "Bearer " + login(email, PASSWORD);
    }

    @Test
    void loginAndTokenVerificationWorkForEveryRole() throws Exception {
        for (String account : List.of(STUDENT, TEACHER, ADMIN)) {
            mockMvc.perform(post("/api/auth/verifier_token").header("Authorization", bearer(account)))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void missingAndInvalidTokenAreRejected() throws Exception {
        mockMvc.perform(post("/api/auth/verifier_token")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/verifier_token").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void badCredentialsDoNotDiscloseAccountExistenceOrLockOutDemoUser() throws Exception {
        for (String email : List.of(STUDENT, STUDENT, STUDENT, "unknown@example.org")) {
            mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "wrong"))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Adresse e-mail ou mot de passe incorrect."));
        }
        assertThat(login(STUDENT, PASSWORD)).isNotBlank();
    }
}

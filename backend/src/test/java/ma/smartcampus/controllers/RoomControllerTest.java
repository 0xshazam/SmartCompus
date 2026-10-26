package ma.smartcampus.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:smartcampus-room-test;DB_CLOSE_DELAY=-1",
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
class RoomControllerTest {

    private static final String PASSWORD = "1234";
    private static final String STUDENT = "etudiant@smartcompus.com";
    // TODO: adapter aux emails réellement seedés pour les deux autres rôles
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
        return json.get("token").asText(); // TODO: adapter si le champ s'appelle accessToken / jwt
    }

    private String bearer(String email) throws Exception {
        return "Bearer " + login(email, PASSWORD);
    }

    // 1. Sans jeton -> 401
    @Test
    void getRooms_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/rooms"))
                .andExpect(status().isUnauthorized());
    }

    // 2. 200, 4 salles, aucune inactive, triées par nom
    @Test
    void getRooms_asStudent_returnsFourActiveRoomsSortedByName() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/rooms")
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[?(@.active == false)]").isEmpty()) // TODO: adapter le nom du champ
                .andReturn();

        JsonNode rooms = objectMapper.readTree(result.getResponse().getContentAsString());
        List<String> names = new ArrayList<>();
        rooms.forEach(r -> names.add(r.get("name").asText()));

        List<String> sorted = new ArrayList<>(names);
        sorted.sort(String.CASE_INSENSITIVE_ORDER); // TODO: aligner sur le tri réel (ORDER BY name)
        assertThat(names).containsExactlyElementsOf(sorted);
    }

    // 3. minCapacity=40 -> A102 et Amphi 1
    @Test
    void getRooms_withMinCapacity40_returnsOnlyA102AndAmphi1() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .param("minCapacity", "40")
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("Salle A102", "Amphi 1")));
    }

    // 4. name=info -> Labo Info 1 (insensible à la casse)
    @Test
    void getRooms_withNameInfo_isCaseInsensitive() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .param("name", "info")
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Labo Info 1"));

        mockMvc.perform(get("/api/rooms")
                        .param("name", "INFO")
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Labo Info 1"));
    }

    // 5. minCapacity invalide -> 400 (et surtout pas 401)
    @Test
    void getRooms_withMinCapacityZero_returns400() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .param("minCapacity", "0")
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getRooms_withMinCapacityNotANumber_returns400() throws Exception {
        mockMvc.perform(get("/api/rooms")
                        .param("minCapacity", "abc")
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isBadRequest());
    }

    // 6. Les trois rôles obtiennent 200
    @Test
    void getRooms_allThreeRoles_return200() throws Exception {
        for (String email : List.of(STUDENT, TEACHER, ADMIN)) {
            mockMvc.perform(get("/api/rooms")
                            .header("Authorization", bearer(email)))
                    .andExpect(status().isOk());
        }
    }
}
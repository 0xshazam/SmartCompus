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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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

    /** Id de la salle nommée {@code name} dans le catalogue (suppose qu'elle existe, cf. seed). */
    private Long roomId(String name) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/rooms")
                        .param("name", name)
                        .header("Authorization", bearer(STUDENT)))
                .andReturn();
        JsonNode rooms = objectMapper.readTree(result.getResponse().getContentAsString());
        return rooms.get(0).get("id").asLong();
    }

    /** Crée une réservation pour {@code email} et renvoie son id. */
    private Long reserve(String email, Long roomId, Instant startAt, Instant endAt) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "roomId", roomId, "startAt", startAt.toString(), "endAt", endAt.toString()));
        MvcResult result = mockMvc.perform(post("/api/reservations")
                        .header("Authorization", bearer(email))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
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
                .andExpect(jsonPath("$[?(@.active == false)]").isEmpty())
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

    // --- GET /api/rooms/available (SC-11 PR2) ---

    // 7. Sans jeton -> 401
    @Test
    void getAvailableRooms_withoutToken_returns401() throws Exception {
        Instant start = Instant.now().truncatedTo(ChronoUnit.MILLIS).plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(1, ChronoUnit.HOURS);
        mockMvc.perform(get("/api/rooms/available")
                        .param("startAt", start.toString())
                        .param("endAt", end.toString()))
                .andExpect(status().isUnauthorized());
    }

    // 8. Aucune réservation sur la période -> toutes les salles actives (4)
    @Test
    void getAvailableRooms_withNoReservations_returnsAllActiveRooms() throws Exception {
        Instant start = Instant.now().truncatedTo(ChronoUnit.MILLIS).plus(2, ChronoUnit.DAYS);
        Instant end = start.plus(1, ChronoUnit.HOURS);
        mockMvc.perform(get("/api/rooms/available")
                        .param("startAt", start.toString())
                        .param("endAt", end.toString())
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
    }

    // 9. Une réservation ACTIVE qui chevauche -> la salle réservée est absente
    @Test
    void getAvailableRooms_withOverlappingActiveReservation_excludesThatRoom() throws Exception {
        Long a102 = roomId("Salle A102");
        Instant start = Instant.now().truncatedTo(ChronoUnit.MILLIS).plus(3, ChronoUnit.DAYS);
        Instant end = start.plus(2, ChronoUnit.HOURS);
        reserve(ADMIN, a102, start, end);

        // même période : A102 absente
        mockMvc.perform(get("/api/rooms/available")
                        .param("startAt", start.toString())
                        .param("endAt", end.toString())
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].name", not(hasItem("Salle A102"))));
    }

    // 10. Réservation qui se termine pile au début de la période demandée -> pas de conflit (créneaux adjacents)
    @Test
    void getAvailableRooms_withReservationEndingAtRequestStart_includesRoom() throws Exception {
        Long a102 = roomId("Salle A102");
        Instant reservedStart = Instant.now().truncatedTo(ChronoUnit.MILLIS).plus(4, ChronoUnit.DAYS);
        Instant reservedEnd = reservedStart.plus(1, ChronoUnit.HOURS);
        reserve(TEACHER, a102, reservedStart, reservedEnd);

        // la période demandée commence exactement quand la réservation finit
        mockMvc.perform(get("/api/rooms/available")
                        .param("startAt", reservedEnd.toString())
                        .param("endAt", reservedEnd.plus(1, ChronoUnit.HOURS).toString())
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", containsInAnyOrder("Salle A101", "Salle A102", "Amphi 1", "Labo Info 1")));
    }

    @Test
    void availableCombinesFiltersAndExcludesPendingRequests() throws Exception {
        Instant start = Instant.now().plus(10, ChronoUnit.DAYS);
        Instant end = start.plus(1, ChronoUnit.HOURS);
        String token = bearer(STUDENT);
        for (int expected : List.of(1, 0)) {
            mockMvc.perform(get("/api/rooms/available").header("Authorization", token)
                            .param("name", "salle").param("minCapacity", "40")
                            .param("startAt", start.toString()).param("endAt", end.toString()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(expected)));
            if (expected == 1) reserve(TEACHER, roomId("Salle A102"), start, end);
        }
    }

    // 11. startAt après endAt -> 400
    @Test
    void getAvailableRooms_withStartAfterEnd_returns400() throws Exception {
        Instant start = Instant.now().truncatedTo(ChronoUnit.MILLIS).plus(5, ChronoUnit.DAYS);
        Instant end = start.minus(1, ChronoUnit.HOURS);
        mockMvc.perform(get("/api/rooms/available")
                        .param("startAt", start.toString())
                        .param("endAt", end.toString())
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isBadRequest());
    }

    // 12. Paramètre manquant -> 400 (pas une erreur 500/générique)
    @Test
    void getAvailableRooms_withMissingEndAt_returns400() throws Exception {
        mockMvc.perform(get("/api/rooms/available")
                        .param("startAt", Instant.now().truncatedTo(ChronoUnit.MILLIS).plus(6, ChronoUnit.DAYS).toString())
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isBadRequest());
    }
}
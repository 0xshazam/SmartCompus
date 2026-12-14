package ma.smartcampus.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import ma.smartcampus.entities.Reservation;
import ma.smartcampus.entities.ReservationStatus;
import ma.smartcampus.entities.Room;
import ma.smartcampus.entities.Utilisateur;
import ma.smartcampus.repository.ReservationRepository;
import ma.smartcampus.repository.RoomRepository;
import ma.smartcampus.repository.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.config.import=",
        "spring.datasource.url=jdbc:h2:mem:smartcampus-reservation-test;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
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
class ReservationControllerTest {
    private static final int YEAR = java.time.Year.now().getValue() + 1;
    private static final String PASSWORD = "1234";
    private static final String STUDENT = "etudiant@smartcompus.com";
    private static final String TEACHER = "professeur@smartcompus.com";
    private static final String ADMIN = "admin@smartcompus.com";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired ReservationRepository reservations;
    @Autowired RoomRepository rooms;
    @Autowired UtilisateurRepository users;

    @BeforeEach
    void clearReservations() {
        reservations.deleteAll();
    }

    @Test
    void reservationEndpoints_withoutToken_return401() throws Exception {
        Room room = activeRooms().get(0);
        mockMvc.perform(post("/api/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-01T09:00:00Z", YEAR + "-11-01T10:00:00Z")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/reservations/mine"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/reservations/1/cancel"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_usesAuthenticatedOwnerAndIgnoresClientUserId() throws Exception {
        Room room = activeRooms().get(0);
        Utilisateur student = users.findByEmail(STUDENT);
        Utilisateur admin = users.findByEmail(ADMIN);
        Map<String, Object> body = request(room.getId(),
                YEAR + "-11-01T09:00:00Z", YEAR + "-11-01T10:00:00Z");
        body.put("userId", admin.getId());
        body.put("status", "ACTIVE");

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", bearer(STUDENT))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roomId").value(room.getId()))
                .andExpect(jsonPath("$.status").value("PENDING"));

        assertThat(reservations.findByOwner_IdOrderByStartAtAsc(student.getId())).hasSize(1);
        assertThat(reservations.findByOwner_IdOrderByStartAtAsc(admin.getId())).isEmpty();
    }

    @Test
    void create_allAuthenticatedRolesAreAllowed() throws Exception {
        Room room = activeRooms().get(0);
        List<String> accounts = List.of(STUDENT, TEACHER, ADMIN);
        for (int index = 0; index < accounts.size(); index++) {
            int hour = 9 + index;
            mockMvc.perform(post("/api/reservations")
                            .header("Authorization", bearer(accounts.get(index)))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody(room.getId(),
                                    YEAR + "-11-02T%02d:00:00Z".formatted(hour),
                                    YEAR + "-11-02T%02d:00:00Z".formatted(hour + 1))))
                    .andExpect(status().isCreated());
        }
    }

    @Test
    void create_invalidOrMalformedPeriod_returns400() throws Exception {
        Room room = activeRooms().get(0);
        String token = bearer(STUDENT);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-03T10:00:00Z", YEAR + "-11-03T10:00:00Z")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("startAt doit être strictement antérieur à endAt"));

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":%d,\"startAt\":\"not-a-date\",\"endAt\":\"2026-11-03T11:00:00Z\"}"
                                .formatted(room.getId())))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_unknownOrInactiveRoom_returns404() throws Exception {
        String token = bearer(STUDENT);
        Room inactive = rooms.findAll().stream().filter(room -> !room.isActive()).findFirst().orElseThrow();

        for (Long roomId : List.of(999_999L, inactive.getId())) {
            mockMvc.perform(post("/api/reservations")
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody(roomId, YEAR + "-11-04T09:00:00Z", YEAR + "-11-04T10:00:00Z")))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Salle introuvable ou inactive"));
        }
    }

    @Test
    void create_rejectsOverlapButAcceptsAdjacentPeriods() throws Exception {
        Room room = activeRooms().get(0);
        String token = bearer(STUDENT);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-05T09:00:00Z", YEAR + "-11-05T10:00:00Z")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-05T09:30:00Z", YEAR + "-11-05T10:30:00Z")))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-05T10:00:00Z", YEAR + "-11-05T11:00:00Z")))
                .andExpect(status().isCreated());

        assertThat(reservations.countByRoom_IdAndStatus(room.getId(), ReservationStatus.PENDING)).isEqualTo(2);
    }

    @Test
    void findMine_returnsOnlyAuthenticatedOwnersReservationsInStartOrder() throws Exception {
        List<Room> activeRooms = activeRooms();
        String studentToken = bearer(STUDENT);
        String teacherToken = bearer(TEACHER);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(activeRooms.get(0).getId(),
                                YEAR + "-11-06T12:00:00Z", YEAR + "-11-06T13:00:00Z")))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(activeRooms.get(0).getId(),
                                YEAR + "-11-06T09:00:00Z", YEAR + "-11-06T10:00:00Z")))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(activeRooms.get(1).getId(),
                                YEAR + "-11-06T10:00:00Z", YEAR + "-11-06T11:00:00Z")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/reservations/mine")
                        .header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].startAt").value(YEAR + "-11-06T09:00:00Z"))
                .andExpect(jsonPath("$[1].startAt").value(YEAR + "-11-06T12:00:00Z"));
    }

    @Test
    void create_twoConcurrentRequests_allowExactlyOneReservation() throws Exception {
        Room room = activeRooms().get(0);
        String token = bearer(STUDENT);
        String body = requestBody(room.getId(), YEAR + "-11-07T09:00:00Z", YEAR + "-11-07T11:00:00Z");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Callable<Integer> request = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/reservations")
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andReturn().getResponse().getStatus();
        };

        try {
            Future<Integer> first = executor.submit(request);
            Future<Integer> second = executor.submit(request);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        assertThat(reservations.countByRoom_IdAndStatus(room.getId(), ReservationStatus.PENDING)).isEqualTo(1);
    }

    @Test
    void cancel_ownerChangesStatusAndFreesTheRoomPeriod() throws Exception {
        Room room = activeRooms().get(0);
        String studentToken = bearer(STUDENT);

        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-08T09:00:00Z", YEAR + "-11-08T10:00:00Z")))
                .andExpect(status().isCreated());
        Long reservationId = reservations.findByOwner_IdOrderByStartAtAsc(users.findByEmail(STUDENT).getId())
                .get(0).getId();

        mockMvc.perform(post("/api/reservations/{reservationId}/cancel", reservationId)
                        .header("Authorization", studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reservationId))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(reservations.findById(reservationId).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CANCELLED);
        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", bearer(TEACHER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-08T09:00:00Z", YEAR + "-11-08T10:00:00Z")))
                .andExpect(status().isCreated());
    }

    @Test
    void cancel_anotherUsersReservation_returns403() throws Exception {
        Room room = activeRooms().get(0);
        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", bearer(STUDENT))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-09T09:00:00Z", YEAR + "-11-09T10:00:00Z")))
                .andExpect(status().isCreated());
        Long reservationId = reservations.findByOwner_IdOrderByStartAtAsc(users.findByEmail(STUDENT).getId())
                .get(0).getId();

        mockMvc.perform(post("/api/reservations/{reservationId}/cancel", reservationId)
                        .header("Authorization", bearer(TEACHER)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Vous ne pouvez annuler que vos propres réservations"));

        assertThat(reservations.findById(reservationId).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.PENDING);
    }

    @Test
    void cancel_unknownReservation_returns404() throws Exception {
        mockMvc.perform(post("/api/reservations/999999/cancel")
                        .header("Authorization", bearer(STUDENT)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Réservation introuvable"));
    }

    @Test
    void cancel_alreadyCancelledReservation_returns409WithoutFurtherChange() throws Exception {
        Room room = activeRooms().get(0);
        String token = bearer(STUDENT);
        mockMvc.perform(post("/api/reservations")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), YEAR + "-11-10T09:00:00Z", YEAR + "-11-10T10:00:00Z")))
                .andExpect(status().isCreated());
        Long reservationId = reservations.findByOwner_IdOrderByStartAtAsc(users.findByEmail(STUDENT).getId())
                .get(0).getId();

        mockMvc.perform(post("/api/reservations/{reservationId}/cancel", reservationId)
                        .header("Authorization", token))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/reservations/{reservationId}/cancel", reservationId)
                        .header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("La réservation est déjà annulée"));

        assertThat(reservations.findById(reservationId).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void onlyAdminCanReviewAndApprovalKeepsTheSlotOccupied() throws Exception {
        String student = bearer(STUDENT);
        String admin = bearer(ADMIN);
        Long room = activeRooms().get(0).getId();
        String body = requestBody(room, YEAR + "-01-01T09:00:00Z", YEAR + "-01-01T10:00:00Z");
        long id = createPending(student, body);
        String decision = "/api/admin/reservations/" + id;

        for (String token : List.of(student, bearer(TEACHER))) {
            mockMvc.perform(get("/api/admin/reservations/pending").header("Authorization", token))
                    .andExpect(status().isForbidden());
            for (String action : List.of("/approve", "/reject")) {
                mockMvc.perform(post(decision + action).header("Authorization", token))
                        .andExpect(status().isForbidden());
            }
        }
        mockMvc.perform(get("/api/admin/reservations/pending").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].ownerEmail").value(STUDENT))
                .andExpect(jsonPath("$[0].roomName").isNotEmpty());
        mockMvc.perform(get("/api/dashboard").header("Authorization", admin))
                .andExpect(jsonPath("$.pendingCount").value(1));
        mockMvc.perform(post(decision + "/approve").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/dashboard").header("Authorization", admin))
                .andExpect(jsonPath("$.pendingCount").value(0));
        mockMvc.perform(post(decision + "/reject").header("Authorization", admin))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/reservations/mine").header("Authorization", student))
                .andExpect(jsonPath("$[0].status").value("ACTIVE"));
        mockMvc.perform(post("/api/reservations").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/reservations/{id}/cancel", id).header("Authorization", student))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void rejectionReleasesSlotAndWithdrawnRequestsCannotBeApproved() throws Exception {
        String teacher = bearer(TEACHER);
        String admin = bearer(ADMIN);
        String body = requestBody(activeRooms().get(0).getId(),
                YEAR + "-01-01T09:00:00Z", YEAR + "-01-01T10:00:00Z");
        long id = createPending(teacher, body);
        mockMvc.perform(post("/api/admin/reservations/{id}/reject", id).header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        mockMvc.perform(post("/api/reservations/{id}/cancel", id).header("Authorization", teacher))
                .andExpect(status().isConflict());
        long next = createPending(teacher, body);
        mockMvc.perform(post("/api/reservations/{id}/cancel", next).header("Authorization", teacher))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/reservations/{id}/approve", next).header("Authorization", admin))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/reservations").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ACTIVE"));
        mockMvc.perform(get("/api/admin/reservations/pending").header("Authorization", admin))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void expiredRequestsCannotBeDecidedAndDoNotBlockLaterBookings() throws Exception {
        String admin = bearer(ADMIN);
        Room room = activeRooms().get(0);
        Instant past = Instant.now().minusSeconds(120);
        Instant future = Instant.now().plusSeconds(3600);
        mockMvc.perform(post("/api/reservations").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody(room.getId(), past.toString(), future.toString())))
                .andExpect(status().isBadRequest());
        var expired = reservations.save(new Reservation(
                room, users.findByEmail(STUDENT), past, future));
        mockMvc.perform(get("/api/admin/reservations/pending").header("Authorization", admin))
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(post("/api/admin/reservations/{id}/approve", expired.getId())
                        .header("Authorization", admin)).andExpect(status().isConflict());
        createPending(bearer(TEACHER), requestBody(room.getId(),
                future.minusSeconds(600).toString(), future.toString()));
    }

    private long createPending(String token, String body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/reservations").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private List<Room> activeRooms() {
        return rooms.findAll().stream().filter(Room::isActive).toList();
    }

    private String bearer(String email) throws Exception {
        return "Bearer " + login(email);
    }

    private String login(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private String requestBody(Long roomId, String startAt, String endAt) throws Exception {
        return objectMapper.writeValueAsString(request(roomId, startAt, endAt));
    }

    private Map<String, Object> request(Long roomId, String startAt, String endAt) {
        Map<String, Object> request = new HashMap<>();
        request.put("roomId", roomId);
        request.put("startAt", Instant.parse(startAt));
        request.put("endAt", Instant.parse(endAt));
        return request;
    }
}

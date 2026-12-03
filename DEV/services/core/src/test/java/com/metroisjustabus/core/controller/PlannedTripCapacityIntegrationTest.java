package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.domain.PlannedTrip;
import com.metroisjustabus.core.domain.PlannedTripRepository;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.security.JwtTokenProvider;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class PlannedTripCapacityIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlannedTripRepository trips;

    @Autowired
    private UserRepository users;

    @Autowired
    private JwtTokenProvider tokens;

    private UUID lineId;
    private UUID scheduleId;
    private UUID tripId;
    private String staffToken;

    @BeforeEach
    void createFixtures() {
        lineId = jdbc.queryForObject("INSERT INTO lines (name) VALUES ('Capacity test line') RETURNING id",
                UUID.class);
        scheduleId = jdbc.queryForObject("""
                INSERT INTO schedules (line_id, name, day_of_week, operational_condition)
                VALUES (?, 'Capacity test schedule', 'MONDAY', 'NORMAL') RETURNING id
                """, UUID.class, lineId);
        tripId = jdbc.queryForObject("""
                INSERT INTO planned_trips (schedule_id, trip_number, updated_at)
                VALUES (?, 'CAP-001', TIMESTAMPTZ '2000-01-01 00:00:00+00') RETURNING id
                """, UUID.class, scheduleId);
        staffToken = tokenFor("staff");
    }

    @Test
    void updateCapacity_staffSetsInitialCapacity_persistsAndAppearsInPublicSchedule() throws Exception {
        mockMvc.perform(update(path(), "{\"capacity\":48}", staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plannedTripId").value(tripId.toString()))
                .andExpect(jsonPath("$.capacity").value(48));

        assertThat(reloadTrip().getCapacity()).isEqualTo(48);
        mockMvc.perform(get("/api/v1/lines/{lineId}/schedules/{scheduleId}", lineId, scheduleId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plannedTrips[0].capacity").value(48));
    }

    @Test
    void updateCapacity_inactiveScheduleAndRepeatedValue_updatesOnce() throws Exception {
        jdbc.update("UPDATE schedules SET is_active = false WHERE id = ?", scheduleId);
        Instant originalUpdate = reloadTrip().getUpdatedAt();

        mockMvc.perform(update(path(), "{\"capacity\":60}", staffToken))
                .andExpect(status().isOk());
        PlannedTrip changedTrip = reloadTrip();
        Instant changedAt = changedTrip.getUpdatedAt();
        assertThat(changedAt).isAfter(originalUpdate);
        String updatedTuple = tripTuple();

        mockMvc.perform(update(path(), "{\"capacity\":60}", staffToken))
                .andExpect(status().isOk());
        PlannedTrip repeatedTrip = reloadTrip();
        assertThat(repeatedTrip.getCapacity()).isEqualTo(60);
        assertThat(repeatedTrip.getUpdatedAt()).isEqualTo(changedAt);
        assertThat(tripTuple()).isEqualTo(updatedTuple);
    }

    @Test
    void updateCapacity_missingInvalidOrPassengerSession_keepsStoredValue() throws Exception {
        mockMvc.perform(update(path(), "{\"capacity\":48}", null))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        mockMvc.perform(update(path(), "{\"capacity\":48}", "invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
        mockMvc.perform(update(path(), "{\"capacity\":48}", tokenFor("passenger")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.error.message").value("Staff permission is required"));

        assertThat(reloadTrip().getCapacity()).isZero();
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    void updateCapacity_invalidBody_returnsBadRequestWithoutWriting(String body) throws Exception {
        mockMvc.perform(update(path(), body, staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        assertThat(reloadTrip().getCapacity()).isZero();
    }

    @Test
    void updateCapacity_invalidUuid_returnsBadRequestWithoutWriting() throws Exception {
        mockMvc.perform(update(path(lineId, scheduleId, "invalid"), "{\"capacity\":48}", staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        assertThat(reloadTrip().getCapacity()).isZero();
    }

    @Test
    void updateCapacity_wrongLineScheduleOrTrip_returnsNotFoundWithoutWriting() throws Exception {
        String body = "{\"capacity\":48}";
        mockMvc.perform(update(path(UUID.randomUUID(), scheduleId, tripId), body, staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PLANNED_TRIP_NOT_FOUND"));
        mockMvc.perform(update(path(lineId, UUID.randomUUID(), tripId), body, staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PLANNED_TRIP_NOT_FOUND"));
        mockMvc.perform(update(path(lineId, scheduleId, UUID.randomUUID()), body, staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PLANNED_TRIP_NOT_FOUND"));

        assertThat(reloadTrip().getCapacity()).isZero();
    }

    private static Stream<String> invalidBodies() {
        return Stream.of("{\"capacity\":0}", "{\"capacity\":-1}", "{\"capacity\":1.5}",
                "{\"capacity\":\"48\"}", "{\"capacity\":true}", "{\"capacity\":2147483648}",
                "{}", "{\"capacity\":null}", "{\"capacity\":", "");
    }

    private String tokenFor(String role) {
        String email = role + "." + UUID.randomUUID() + "@example.test";
        User user = users.saveAndFlush(new User(email, "unused", "Capacity test user", role));
        return tokens.generateToken(user);
    }

    private PlannedTrip reloadTrip() {
        entityManager.clear();
        return trips.findById(tripId).orElseThrow();
    }

    private String tripTuple() {
        return jdbc.queryForObject("SELECT ctid::text FROM planned_trips WHERE id = ?", String.class, tripId);
    }

    private String path() {
        return path(lineId, scheduleId, tripId);
    }

    private String path(UUID lineId, UUID scheduleId, Object tripId) {
        return "/api/v1/lines/" + lineId + "/schedules/" + scheduleId + "/planned-trips/" + tripId + "/capacity";
    }

    private MockHttpServletRequestBuilder update(String uri, String body, String token) {
        MockHttpServletRequestBuilder request = put(uri).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return request;
    }
}

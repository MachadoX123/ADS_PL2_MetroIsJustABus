package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.Direction;
import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.LineRepository;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.domain.PlannedTrip;
import com.metroisjustabus.core.domain.PlannedTripRepository;
import com.metroisjustabus.core.domain.Schedule;
import com.metroisjustabus.core.domain.ScheduleRepository;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PlannedTripCapacityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private LineRepository lines;

    @Autowired
    private ScheduleRepository schedules;

    @Autowired
    private PlannedTripRepository trips;

    @Autowired
    private UserRepository users;

    @Autowired
    private JwtTokenProvider tokens;

    private Line line;
    private Schedule schedule;
    private PlannedTrip trip;
    private String staffToken;

    @BeforeEach
    void createFixtures() {
        line = lines.save(new Line("Capacity test line", "Capacity test"));
        schedule = schedules.save(new Schedule(line, "Capacity test schedule", DayOfWeek.MONDAY,
                OperationalCondition.NORMAL));
        trip = trips.saveAndFlush(new PlannedTrip(schedule, "CAP-001", 0, Direction.OUTBOUND));
        staffToken = tokenFor("staff");
    }

    @Test
    void updateCapacity_staffSetsInitialCapacity_persistsAndAppearsInPublicSchedule() throws Exception {
        mockMvc.perform(update(path(), "{\"capacity\":48}", staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plannedTripId").value(trip.getId().toString()))
                .andExpect(jsonPath("$.capacity").value(48));

        assertThat(reloadTrip().getCapacity()).isEqualTo(48);
        mockMvc.perform(get("/api/v1/lines/{lineId}/schedules/{scheduleId}", line.getId(), schedule.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plannedTrips[0].capacity").value(48));
    }

    @Test
    void updateCapacity_inactiveScheduleAndRepeatedValue_updatesOnce() throws Exception {
        schedule.setActive(false);
        schedules.saveAndFlush(schedule);
        Instant originalUpdate = trip.getUpdatedAt();

        mockMvc.perform(update(path(), "{\"capacity\":60}", staffToken))
                .andExpect(status().isOk());
        PlannedTrip changedTrip = reloadTrip();
        Instant changedAt = changedTrip.getUpdatedAt();
        assertThat(changedAt).isAfter(originalUpdate);

        mockMvc.perform(update(path(), "{\"capacity\":60}", staffToken))
                .andExpect(status().isOk());
        PlannedTrip repeatedTrip = reloadTrip();
        assertThat(repeatedTrip.getCapacity()).isEqualTo(60);
        assertThat(repeatedTrip.getUpdatedAt()).isEqualTo(changedAt);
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
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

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
        mockMvc.perform(update(path(line.getId(), schedule.getId(), "invalid"), "{\"capacity\":48}", staffToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        assertThat(reloadTrip().getCapacity()).isZero();
    }

    @Test
    void updateCapacity_wrongLineScheduleOrTrip_returnsNotFoundWithoutWriting() throws Exception {
        String body = "{\"capacity\":48}";
        mockMvc.perform(update(path(UUID.randomUUID(), schedule.getId(), trip.getId()), body, staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PLANNED_TRIP_NOT_FOUND"));
        mockMvc.perform(update(path(line.getId(), UUID.randomUUID(), trip.getId()), body, staffToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PLANNED_TRIP_NOT_FOUND"));
        mockMvc.perform(update(path(line.getId(), schedule.getId(), UUID.randomUUID()), body, staffToken))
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
        return trips.findById(trip.getId()).orElseThrow();
    }

    private String path() {
        return path(line.getId(), schedule.getId(), trip.getId());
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

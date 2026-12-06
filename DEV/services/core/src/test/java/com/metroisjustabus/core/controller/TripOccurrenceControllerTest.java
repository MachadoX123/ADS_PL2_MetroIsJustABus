package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.security.JwtTokenProvider;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class TripOccurrenceControllerTest {

    private static final String PATH = "/api/v1/trip-occurrences/{plannedTripId}/{serviceDate}";
    private static final UUID SEEDED_TRIP = UUID.fromString("880e8400-e29b-41d4-a716-446655440000");
    private static final LocalDate DEPARTURE = LocalDate.of(2026, 11, 30);

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;

    @Test
    void resolve_repeatedStaffRequest_returnsResolverUuidAndDepartureDate() throws Exception {
        String staff = bearer("staff");
        String initialResponse = mvc.perform(put(PATH, SEEDED_TRIP, DEPARTURE)
                        .header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.occurrenceId").isString())
                .andExpect(jsonPath("$.plannedTripId").value(SEEDED_TRIP.toString()))
                .andExpect(jsonPath("$.serviceDate").value(DEPARTURE.toString()))
                .andExpect(jsonPath("$.scheduledDeparture").value("2026-11-30T07:00:00Z"))
                .andExpect(jsonPath("$.scheduledArrival").value("2026-11-30T07:28:00Z"))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(put(PATH, SEEDED_TRIP, DEPARTURE).header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isOk())
                .andExpect(content().json(initialResponse, true));
        assertThat(occurrences()).isEqualTo(1);
    }

    @Test
    void resolve_summerTripAcrossMidnight_returnsTimetableInstantsAndKeepsDepartureDate() throws Exception {
        LocalDate summerDeparture = LocalDate.of(2026, 8, 3);
        jdbc.update("""
                UPDATE daily_occurrences
                SET expected_time = TIME '23:54' + (sequence_number - 1) * INTERVAL '2 minutes'
                WHERE planned_trip_id = ?
                """, SEEDED_TRIP);

        mvc.perform(put(PATH, SEEDED_TRIP, summerDeparture).header(HttpHeaders.AUTHORIZATION, bearer("staff")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceDate").value(summerDeparture.toString()))
                .andExpect(jsonPath("$.scheduledDeparture").value("2026-08-03T22:54:00Z"))
                .andExpect(jsonPath("$.scheduledArrival").value("2026-08-03T23:22:00Z"));
    }

    @Test
    void resolve_tripWithoutStopTimes_rejectsWithoutCreatingOccurrence() throws Exception {
        jdbc.update("DELETE FROM daily_occurrences WHERE planned_trip_id = ?", SEEDED_TRIP);

        mvc.perform(put(PATH, SEEDED_TRIP, DEPARTURE).header(HttpHeaders.AUTHORIZATION, bearer("staff")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TRIP_NOT_SCHEDULED"));
        assertThat(occurrences()).isZero();
    }

    @Test
    void resolve_anonymousRequest_rejectsBeforeCallingResolver() throws Exception {
        mvc.perform(put(PATH, SEEDED_TRIP, DEPARTURE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        assertThat(occurrences()).isZero();
    }

    @Test
    void resolve_passengerRequest_rejectsBeforeCallingResolver() throws Exception {
        mvc.perform(put(PATH, SEEDED_TRIP, DEPARTURE).header(HttpHeaders.AUTHORIZATION, bearer("passenger")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.error.message").value("Staff permission is required"));
        assertThat(occurrences()).isZero();
    }

    @Test
    void resolve_invalidIdentityOrServiceDate_returnsBadRequest() throws Exception {
        String staff = bearer("staff");
        for (String date : new String[] {"2026-2-03", "2026-02-30", "0000-11-30", "+12026-11-30"}) {
            mvc.perform(put(PATH, SEEDED_TRIP, date).header(HttpHeaders.AUTHORIZATION, staff))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        for (String trip : new String[] {"invalid", "1-1-1-1-1"}) {
            mvc.perform(put(PATH, trip, DEPARTURE).header(HttpHeaders.AUTHORIZATION, staff))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        assertThat(occurrences()).isZero();
    }

    @Test
    void resolve_unknownTrip_returnsResolverError() throws Exception {
        mvc.perform(put(PATH, UUID.randomUUID(), DEPARTURE).header(HttpHeaders.AUTHORIZATION, bearer("staff")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PLANNED_TRIP_NOT_FOUND"));
        assertThat(occurrences()).isZero();
    }

    @Test
    void resolve_wrongDepartureWeekday_returnsNotScheduledWithoutCreatingOccurrence() throws Exception {
        String staff = bearer("staff");
        LocalDate wrongDate = DEPARTURE.plusDays(1);
        mvc.perform(put(PATH, SEEDED_TRIP, wrongDate).header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TRIP_NOT_SCHEDULED"));
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM trip_occurrences WHERE planned_trip_id = ? AND service_date = ?
                """, Long.class, SEEDED_TRIP, wrongDate)).isZero();

        mvc.perform(put(PATH, SEEDED_TRIP, DEPARTURE).header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceDate").value(DEPARTURE.toString()));
    }

    @Test
    void resolve_inactiveScheduleOrLine_returnsNotScheduledWithoutCreatingOccurrence() throws Exception {
        UUID scheduleId = jdbc.queryForObject("SELECT schedule_id FROM planned_trips WHERE id = ?",
                UUID.class, SEEDED_TRIP);
        String staff = bearer("staff");
        jdbc.update("UPDATE schedules SET is_active = false WHERE id = ?", scheduleId);
        mvc.perform(put(PATH, SEEDED_TRIP, DEPARTURE).header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TRIP_NOT_SCHEDULED"));

        jdbc.update("UPDATE schedules SET is_active = true WHERE id = ?", scheduleId);
        jdbc.update("UPDATE lines SET is_active = false WHERE id = (SELECT line_id FROM schedules WHERE id = ?)",
                scheduleId);
        mvc.perform(put(PATH, SEEDED_TRIP, DEPARTURE).header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TRIP_NOT_SCHEDULED"));
        assertThat(occurrences()).isZero();
    }

    private long occurrences() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM trip_occurrences WHERE service_date = ?",
                Long.class, DEPARTURE);
    }

    private String bearer(String role) {
        User user = users.saveAndFlush(new User(UUID.randomUUID() + "@example.test", "unused", "Fixture", role));
        return "Bearer " + tokens.generateToken(user);
    }
}

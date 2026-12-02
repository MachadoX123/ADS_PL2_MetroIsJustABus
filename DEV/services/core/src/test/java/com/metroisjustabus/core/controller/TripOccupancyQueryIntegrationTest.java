package com.metroisjustabus.core.controller;

import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.security.JwtTokenProvider;
import com.metroisjustabus.core.service.TripOccupancyService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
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
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class TripOccupancyQueryIntegrationTest {

    private static final String PUBLIC_PATH = "/api/v1/lines/{lineId}/trip-occupancy";
    private static final String STAFF_PATH = "/api/v1/lines/{lineId}/staff/trip-occupancy";
    private static final LocalDate TODAY = LocalDate.of(2026, 7, 11);
    private static final String YESTERDAY = "2026-07-10";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @TestConfiguration
    static class FixedTime {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-07-10T23:30:00Z"), ZoneId.of("Europe/Lisbon"));
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TripOccupancyService occupancy;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;

    private UUID lineId;
    private UUID scheduleId;

    @BeforeEach
    void createFixtures() {
        lineId = jdbc.queryForObject("INSERT INTO lines (name) VALUES ('Occupancy test line') RETURNING id",
                UUID.class);
        scheduleId = jdbc.queryForObject("""
                INSERT INTO schedules (line_id, name, day_of_week, operational_condition)
                VALUES (?, 'Occupancy test schedule', 'SATURDAY', 'NORMAL') RETURNING id
                """, UUID.class, lineId);
    }

    @Test
    void readPublic_currentOrFutureFullOccurrence_returnsOnlyAvailability() throws Exception {
        UUID trip = createTrip(1);
        recordValidations(trip, TODAY, 2);
        recordValidations(trip, TODAY.plusDays(1), 0);

        mvc.perform(get(PUBLIC_PATH, lineId).param("serviceDate", TODAY.toString()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.serviceDate").value(TODAY.toString()))
                .andExpect(jsonPath("$.trips[0].plannedTripId").value(trip.toString()))
                .andExpect(jsonPath("$.trips[0].capacity").value(1))
                .andExpect(jsonPath("$.trips[0].availableSeats").value(0))
                .andExpect(jsonPath("$.trips[0].full").value(true))
                .andExpect(jsonPath("$.trips[0].occupancy").doesNotHaveJsonPath());

        mvc.perform(get(PUBLIC_PATH, lineId).param("serviceDate", TODAY.plusDays(1).toString())
                        .header(HttpHeaders.AUTHORIZATION, bearer("passenger")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trips[0].availableSeats").value(1))
                .andExpect(jsonPath("$.trips[0].full").value(false))
                .andExpect(jsonPath("$.trips[0].occupancy").doesNotHaveJsonPath());
    }

    @Test
    void readStaff_pastDate_returnsExactCountAndRequiresStaffRole() throws Exception {
        UUID trip = createTrip(2);
        recordValidations(trip, LocalDate.parse(YESTERDAY), 3);

        mvc.perform(get(STAFF_PATH, lineId).param("serviceDate", YESTERDAY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        mvc.perform(head(STAFF_PATH, lineId).param("serviceDate", YESTERDAY))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(STAFF_PATH, lineId).param("serviceDate", YESTERDAY)
                        .header(HttpHeaders.AUTHORIZATION, bearer("passenger")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.error.message").value("Staff permission is required"));
        mvc.perform(get(STAFF_PATH, lineId).param("serviceDate", YESTERDAY)
                        .header(HttpHeaders.AUTHORIZATION, bearer("staff")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.trips[0].occupancy").value(3))
                .andExpect(jsonPath("$.trips[0].availableSeats").value(0))
                .andExpect(jsonPath("$.trips[0].full").value(true));
    }

    @Test
    void readStaff_missingOccurrenceOrCapacity_distinguishesUnavailableFromZeroWithoutWrites() throws Exception {
        UUID trip = createTrip(0);
        String staff = bearer("staff");
        recordValidations(trip, TODAY.plusDays(1), 0);

        mvc.perform(get(STAFF_PATH, lineId).param("serviceDate", TODAY.plusDays(1).toString())
                        .header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trips[0].capacity").value(nullValue()))
                .andExpect(jsonPath("$.trips[0].occupancy").value(0))
                .andExpect(jsonPath("$.trips[0].availableSeats").value(nullValue()))
                .andExpect(jsonPath("$.trips[0].full").value(nullValue()));
        jdbc.update("UPDATE planned_trips SET capacity = 30 WHERE id = ?", trip);
        mvc.perform(get(STAFF_PATH, lineId).param("serviceDate", TODAY.toString())
                        .header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trips[0].capacity").value(30))
                .andExpect(jsonPath("$.trips[0].occupancy").value(nullValue()))
                .andExpect(jsonPath("$.trips[0].availableSeats").value(nullValue()))
                .andExpect(jsonPath("$.trips[0].full").value(nullValue()));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM trip_occurrences WHERE planned_trip_id = ?",
                Long.class, trip)).isEqualTo(1);
    }

    @Test
    void readPublic_invalidDateOrId_returnsValidationError() throws Exception {
        for (String date : new String[] {YESTERDAY, "2026-07-1", "2026-09-31", "0000-07-11", ""}) {
            mvc.perform(get(PUBLIC_PATH, lineId).param("serviceDate", date))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        mvc.perform(get(PUBLIC_PATH, lineId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mvc.perform(get(PUBLIC_PATH, "invalid").param("serviceDate", TODAY.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void readPublic_missingOrInactiveLine_returnsNotFoundAndInactiveSchedulesAreExcluded() throws Exception {
        createTrip(40);
        jdbc.update("UPDATE schedules SET is_active = false WHERE id = ?", scheduleId);
        mvc.perform(get(PUBLIC_PATH, lineId).param("serviceDate", TODAY.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trips").isEmpty());

        jdbc.update("UPDATE lines SET is_active = false WHERE id = ?", lineId);
        for (UUID candidate : new UUID[] {lineId, UUID.randomUUID()}) {
            mvc.perform(get(PUBLIC_PATH, candidate).param("serviceDate", TODAY.toString()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("LINE_NOT_FOUND"));
        }
    }

    private UUID createTrip(int capacity) {
        return jdbc.queryForObject("""
                INSERT INTO planned_trips (schedule_id, trip_number, capacity)
                VALUES (?, ?, ?) RETURNING id
                """, UUID.class, scheduleId, UUID.randomUUID().toString(), capacity);
    }

    private void recordValidations(UUID trip, LocalDate date, int count) {
        var occurrence = occupancy.resolveOrCreateOccurrence(trip, date);
        for (int index = 0; index < count; index++) {
            occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());
        }
    }

    private String bearer(String role) {
        User user = users.saveAndFlush(new User(UUID.randomUUID() + "@example.test", "unused", "Fixture", role));
        return "Bearer " + tokens.generateToken(user);
    }
}

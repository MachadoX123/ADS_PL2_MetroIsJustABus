package com.metroisjustabus.core.staff;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.Direction;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.security.JwtTokenProvider;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class StaffNetworkIntegrationTest {

    private static final String STAFF_LINES = "/api/v1/staff/lines";
    private static final String STAFF_STOPS = "/api/v1/staff/stops";
    private static final String LINE_STOPS = STAFF_LINES + "/{lineId}/stops";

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
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;

    private String staffToken;

    @BeforeEach
    void authenticateStaff() {
        staffToken = tokenFor("staff");
    }

    @Test
    void migration_upgradeFromV16_keepsStopsActiveAndPreservesRouteLinks() {
        String schema = "rf048_upgrade";
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(schema).target("16").load().migrate();
        String url = POSTGRES.getJdbcUrl();
        JdbcTemplate legacy = new JdbcTemplate(new DriverManagerDataSource(
                url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema,
                POSTGRES.getUsername(), POSTGRES.getPassword()));

        UUID stop = legacy.queryForObject("""
                INSERT INTO stops (name, latitude, longitude) VALUES ('Existing stop', 38.72, -9.15) RETURNING id
                """, UUID.class);
        UUID line = legacy.queryForObject("INSERT INTO lines (name) VALUES ('Existing line') RETURNING id", UUID.class);
        legacy.update("INSERT INTO line_stops (line_id, stop_id, sequence_number) VALUES (?, ?, 1)", line, stop);

        Flyway upgrade = Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(schema).target("17").load();
        assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(legacy.queryForObject("SELECT is_active FROM stops WHERE id = ?", Boolean.class, stop)).isTrue();
        assertThat(legacy.queryForObject("""
                SELECT stop_id FROM line_stops WHERE line_id = ? AND sequence_number = 1
                """, UUID.class, line)).isEqualTo(stop);
    }

    @Test
    void network_guestAndPassengerReceiveUnauthorizedAndForbidden_keepsPublicReadsAvailable() throws Exception {
        String passengerToken = tokenFor("passenger");
        UUID missingId = UUID.randomUUID();
        List<MockHttpServletRequestBuilder> requests = List.of(
                get(STAFF_LINES), post(STAFF_LINES), patch(STAFF_LINES + "/{id}", missingId),
                get(STAFF_STOPS), post(STAFF_STOPS), patch(STAFF_STOPS + "/{id}", missingId),
                get(LINE_STOPS, missingId), put(LINE_STOPS, missingId));

        for (MockHttpServletRequestBuilder request : requests) {
            mvc.perform(request).andExpect(status().isUnauthorized());
            mvc.perform(authorize(request, passengerToken)).andExpect(status().isForbidden());
        }
        mvc.perform(authorize(get(STAFF_LINES), staffToken)).andExpect(status().isOk());
        mvc.perform(authorize(get(STAFF_STOPS), staffToken)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/lines")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/stops")).andExpect(status().isOk());
    }

    @Test
    void network_createEditAndDeactivate_keepsIdsAndFiltersPublicReads() throws Exception {
        String uniqueName = "RF048 " + UUID.randomUUID();
        UUID firstStop = createStop(uniqueName + " first");
        UUID secondStop = createStop(uniqueName + " second");
        UUID line = createLine(uniqueName, List.of(firstStop, secondStop));
        UUID schedule = createSchedule(line);

        mvc.perform(staffJson(patch(STAFF_LINES + "/{id}", line), Map.of("name", uniqueName + " edited")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(line.toString()));
        mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", secondStop),
                Map.of("name", uniqueName + " terminal", "longitude", -9.14)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(secondStop.toString()));

        mvc.perform(get("/api/v1/lines/{id}", line)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(uniqueName + " edited"))
                .andExpect(jsonPath("$.stops[1].stopName").value(uniqueName + " terminal"));
        mvc.perform(get("/api/v1/stops/{id}", secondStop)).andExpect(status().isOk())
                .andExpect(jsonPath("$.longitude").value(-9.14))
                .andExpect(jsonPath("$.lineIds", hasItem(line.toString())));
        mvc.perform(get("/api/v1/lines/{id}/schedules/by-condition", line).param("dayOfWeek", "MONDAY"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(schedule.toString()));

        mvc.perform(staffJson(patch(STAFF_LINES + "/{id}", line), Map.of("isActive", false)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(false));
        mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", firstStop), Map.of("isActive", false)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(false));

        mvc.perform(get("/api/v1/lines/{id}", line)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/lines/search").param("name", uniqueName))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/stops/{id}", firstStop)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/stops/{id}/lines", firstStop)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/stops/search").param("name", uniqueName + " first"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/stops/full")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(firstStop.toString()))));
        mvc.perform(get("/api/v1/stops/{id}/lines", secondStop)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/stops/{id}", secondStop)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lineIds.length()").value(0));
        mvc.perform(get("/api/v1/stops/by-line/{id}", line))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/lines/{id}/schedules/{scheduleId}", line, schedule))
                .andExpect(status().isNotFound());
        for (String view : List.of("", "/full")) {
            mvc.perform(get("/api/v1/lines/{id}/schedules" + view, line))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        }
        mvc.perform(get("/api/v1/lines/{id}/schedules/by-condition", line).param("dayOfWeek", "MONDAY"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        mvc.perform(authorize(get(STAFF_LINES), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].isActive".formatted(line), hasItem(false)));
        mvc.perform(authorize(get(STAFF_STOPS), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].isActive".formatted(firstStop), hasItem(false)));
        mvc.perform(staffJson(patch(STAFF_LINES + "/{id}", line), Map.of("isActive", true)))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", firstStop), Map.of("isActive", true)))
                .andExpect(status().isOk());
        mvc.perform(staffJson(patch(STAFF_LINES + "/{id}", line), Map.of("isActive", true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(true));
        mvc.perform(get("/api/v1/lines/{id}/schedules/{scheduleId}", line, schedule))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(schedule.toString()));
    }

    @Test
    void replaceRoute_compatibleLegacyInboundTrip_savesRequestedOrderAndPreservesTrip() throws Exception {
        UUID firstStop = createStop("RF048 route first");
        UUID secondStop = createStop("RF048 route second");
        UUID thirdStop = createStop("RF048 route third");
        UUID line = createLine("RF048 reorder", List.of(firstStop, secondStop, thirdStop));
        UUID schedule = createSchedule(line);
        UUID trip = createTrip(schedule, Direction.INBOUND, firstStop, secondStop);

        List<UUID> revisedOrder = List.of(thirdStop, firstStop, secondStop);
        mvc.perform(staffJson(put(LINE_STOPS, line), Map.of("stopIds", revisedOrder)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stopId").value(thirdStop.toString()))
                .andExpect(jsonPath("$[0].sequenceNumber").value(1));
        mvc.perform(authorize(get(LINE_STOPS, line), staffToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[2].stopId").value(secondStop.toString()));
        mvc.perform(get("/api/v1/lines/{id}", line)).andExpect(status().isOk())
                .andExpect(jsonPath("$.stops[0].stopId").value(thirdStop.toString()));
        assertThat(storedRoute(line)).containsExactlyElementsOf(revisedOrder);
        assertThat(jdbc.queryForList("""
                SELECT stop_id FROM daily_occurrences WHERE planned_trip_id = ? ORDER BY sequence_number
                """, UUID.class, trip)).containsExactly(firstStop, secondStop);
    }

    @Test
    void replaceRoute_activeTripConflict_rollsBackAndAllowsRetryAfterScheduleIsInactive() throws Exception {
        UUID firstStop = createStop("RF048 conflict first");
        UUID secondStop = createStop("RF048 conflict second");
        UUID line = createLine("RF048 conflict", List.of(firstStop, secondStop));
        UUID schedule = createSchedule(line);
        UUID trip = createTrip(schedule, Direction.INBOUND, firstStop, secondStop);

        for (List<UUID> invalidRoute : List.of(List.of(firstStop), List.of(secondStop, firstStop))) {
            mvc.perform(staffJson(put(LINE_STOPS, line), Map.of("stopIds", invalidRoute)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.details.conflictingTrips[0].id").value(trip.toString()))
                    .andExpect(jsonPath("$.error.details.conflictingTrips[0].scheduleId").value(schedule.toString()))
                    .andExpect(jsonPath("$.error.details.conflictingTrips[0].tripNumber").value("RF048-INBOUND"));
            assertThat(storedRoute(line)).containsExactly(firstStop, secondStop);
        }

        jdbc.update("UPDATE schedules SET is_active = false WHERE id = ?", schedule);
        mvc.perform(staffJson(put(LINE_STOPS, line), Map.of("stopIds", List.of(firstStop))))
                .andExpect(status().isOk());
        assertThat(storedRoute(line)).containsExactly(firstStop);
    }

    @Test
    void updateLine_reactivateWithIncompatibleTrip_keepsLineInactiveUntilRouteIsRepaired() throws Exception {
        UUID firstStop = createStop("RF048 reactivation first");
        UUID secondStop = createStop("RF048 reactivation second");
        UUID line = createLine("RF048 reactivation", List.of(firstStop, secondStop));
        UUID trip = createTrip(createSchedule(line), Direction.OUTBOUND, firstStop, secondStop);

        mvc.perform(staffJson(patch(STAFF_LINES + "/{id}", line), Map.of("isActive", false)))
                .andExpect(status().isOk());
        mvc.perform(staffJson(put(LINE_STOPS, line), Map.of("stopIds", List.of(secondStop, firstStop))))
                .andExpect(status().isOk());
        mvc.perform(staffJson(patch(STAFF_LINES + "/{id}", line), Map.of("isActive", true)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.details.conflictingTrips[0].id").value(trip.toString()));
        mvc.perform(get("/api/v1/lines/{id}", line)).andExpect(status().isNotFound());

        mvc.perform(staffJson(put(LINE_STOPS, line), Map.of("stopIds", List.of(firstStop, secondStop))))
                .andExpect(status().isOk());
        mvc.perform(staffJson(patch(STAFF_LINES + "/{id}", line), Map.of("isActive", true)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(true));
    }

    @Test
    void updateStop_activeLineUsesSharedStop_rejectsDeactivationUntilLineReferencesAreRemoved() throws Exception {
        UUID stop = createStop("RF048 shared stop");
        UUID extra = createStop("RF048 additional stop");
        UUID firstLine = createLine("RF048 first route", List.of(stop, extra));
        UUID secondLine = createLine("RF048 second route", List.of(stop));
        mvc.perform(staffJson(put(LINE_STOPS, firstLine), Map.of("stopIds", List.of(extra))))
                .andExpect(status().isOk());

        mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", stop), Map.of("isActive", false)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("STOP_IN_USE"));
        mvc.perform(get("/api/v1/stops/{id}", stop)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lineIds", hasItem(secondLine.toString())));

        mvc.perform(staffJson(put(LINE_STOPS, secondLine), Map.of("stopIds", List.of())))
                .andExpect(status().isOk());
        mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", stop), Map.of("isActive", false)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(false));
    }

    @Test
    void replaceRoute_invalidInput_rejectsWithoutPartiallyReplacingTheRoute() throws Exception {
        UUID stop = createStop("RF048 existing");
        UUID inactiveStop = createStop("RF048 inactive");
        UUID line = createLine("RF048 validation", List.of(stop));
        mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", inactiveStop), Map.of("isActive", false)))
                .andExpect(status().isOk());

        for (List<UUID> invalidRoute : List.of(List.of(stop, stop), List.of(stop, inactiveStop),
                List.of(stop, UUID.randomUUID()))) {
            mvc.perform(staffJson(put(LINE_STOPS, line), Map.of("stopIds", invalidRoute)))
                    .andExpect(status().isUnprocessableEntity());
        }
        mvc.perform(staffJson(put(LINE_STOPS, line), Map.of())).andExpect(status().isBadRequest());
        mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", stop), Map.of("latitude", 91)))
                .andExpect(status().isBadRequest());
        mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", "not-a-uuid"), Map.of("isActive", false)))
                .andExpect(status().isBadRequest());
        assertThat(storedRoute(line)).containsExactly(stop);
    }

    @Test
    void network_concurrentRouteAndStopWrites_neverPublishesAnInactiveStop() throws Exception {
        UUID firstStop = createStop("RF048 concurrent existing");
        UUID stop = createStop("RF048 concurrent candidate");
        UUID line = createLine("RF048 concurrent", List.of(firstStop));
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var route = executor.submit(() -> {
                start.await();
                return mvc.perform(staffJson(put(LINE_STOPS, line), Map.of("stopIds", List.of(firstStop, stop))))
                        .andReturn().getResponse().getStatus();
            });
            var deactivate = executor.submit(() -> {
                start.await();
                return mvc.perform(staffJson(patch(STAFF_STOPS + "/{id}", stop), Map.of("isActive", false)))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();
            int routeStatus = route.get(15, TimeUnit.SECONDS);
            int stopStatus = deactivate.get(15, TimeUnit.SECONDS);

            if (routeStatus == 200) {
                assertThat(stopStatus).isEqualTo(409);
                assertThat(storedRoute(line)).containsExactly(firstStop, stop);
            } else {
                assertThat(routeStatus).isEqualTo(422);
                assertThat(stopStatus).isEqualTo(200);
                assertThat(storedRoute(line)).containsExactly(firstStop);
            }
        }
    }

    private UUID createStop(String name) throws Exception {
        return createdId(post(STAFF_STOPS), Map.of("name", name, "latitude", 38.72, "longitude", -9.15));
    }

    private UUID createLine(String name, List<UUID> stopIds) throws Exception {
        return createdId(post(STAFF_LINES), Map.of("name", name, "stopIds", stopIds));
    }

    private UUID createdId(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        String response = mvc.perform(staffJson(request, body)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(response).get("id").asText());
    }

    private UUID createSchedule(UUID line) {
        return jdbc.queryForObject("""
                INSERT INTO schedules (line_id, name, day_of_week, operational_condition)
                VALUES (?, 'RF048 Test Schedule', 'MONDAY', 'NORMAL') RETURNING id
                """, UUID.class, line);
    }

    private UUID createTrip(UUID schedule, Direction direction, UUID firstStop, UUID secondStop) {
        UUID trip = jdbc.queryForObject("""
                INSERT INTO planned_trips (schedule_id, trip_number, direction)
                VALUES (?, ?, CAST(? AS direction_enum)) RETURNING id
                """, UUID.class, schedule, "RF048-" + direction, direction.name());
        jdbc.update("""
                INSERT INTO daily_occurrences (planned_trip_id, stop_id, expected_time, sequence_number)
                VALUES (?, ?, TIME '08:00:00', 1), (?, ?, TIME '08:10:00', 2)
                """, trip, firstStop, trip, secondStop);
        return trip;
    }

    private List<UUID> storedRoute(UUID line) {
        return jdbc.queryForList("""
                SELECT stop_id FROM line_stops WHERE line_id = ? ORDER BY sequence_number
                """, UUID.class, line);
    }

    private MockHttpServletRequestBuilder staffJson(MockHttpServletRequestBuilder request, Map<String, ?> body)
            throws Exception {
        return authorize(request, staffToken).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
    }

    private static MockHttpServletRequestBuilder authorize(MockHttpServletRequestBuilder request, String jwt) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt);
    }

    private String tokenFor(String role) {
        User user = users.save(new User(role + UUID.randomUUID() + "@example.test", "unused-hash", "Network test", role));
        return tokens.generateToken(user);
    }
}

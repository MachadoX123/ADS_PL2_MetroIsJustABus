package com.metroisjustabus.core.staff;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.UpdateSchedule;
import com.metroisjustabus.core.staff.timetable.StaffTimetableService;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.security.JwtTokenProvider;
import com.metroisjustabus.core.service.TripOccupancyService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class StaffTimetableIntegrationTest {

    private static final String STAFF_LINES = "/api/v1/staff/lines";
    private static final String PUBLIC_LINES = "/api/v1/lines";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("core.outbox.relay.enabled", () -> false);
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private TripOccupancyService occupancy;
    @Autowired private StaffTimetableService timetable;
    @Autowired private PlatformTransactionManager transactions;

    private UUID line;
    private UUID firstStop;
    private UUID lastStop;
    private User staffUser;
    private String staffToken;

    @BeforeEach
    void seedLineAndStaff() {
        line = jdbc.queryForObject("INSERT INTO lines (name) VALUES ('RF049 line') RETURNING id", UUID.class);
        firstStop = createStop("RF049 first");
        lastStop = createStop("RF049 last");
        jdbc.update("""
                INSERT INTO line_stops (line_id, stop_id, sequence_number)
                VALUES (?, ?, 1), (?, ?, 2)
                """, line, firstStop, line, lastStop);
        staffUser = newUser("staff");
        staffToken = tokens.generateToken(staffUser);
    }

    @Test
    void timetable_createAndEditScheduleAndTrip_publishesRevisedTimesAndCapacity() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createTrip(schedule);

        mvc.perform(staffJson(patch(schedules() + "/" + schedule), Map.of(
                "name", "RF049 holiday service", "dayOfWeek", "SUNDAY", "operationalCondition", "HOLIDAY")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(schedule.toString()));
        mvc.perform(staffJson(patch(trips(schedule) + "/" + trip), Map.of("stopTimes",
                List.of(stopTime(firstStop, "08:05"), stopTime(lastStop, "08:10")))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(trip.toString()));

        mvc.perform(get(PUBLIC_LINES + "/" + line + "/schedules/by-condition")
                        .param("dayOfWeek", "SUNDAY").param("operationalCondition", "HOLIDAY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("RF049 holiday service"))
                .andExpect(jsonPath("$[0].plannedTrips[0].id").value(trip.toString()))
                .andExpect(jsonPath("$[0].plannedTrips[0].capacity").value(42))
                .andExpect(jsonPath("$[0].plannedTrips[0].dailyOccurrences[0].expectedTime").value("08:05:00"));
    }

    @Test
    void updateSchedule_publishedDayChange_recordsBothDaysAndSkipsNoOps() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createTrip(schedule);
        String route = schedules() + "/" + schedule;
        int previous = lineEvents("SCHEDULE_CHANGED").size();

        mvc.perform(staffJson(patch(route), Map.of("dayOfWeek", "TUESDAY"))
                        .header("X-Correlation-ID", "rf053-schedule"))
                .andExpect(status().isOk());
        mvc.perform(staffJson(patch(route), Map.of("dayOfWeek", "TUESDAY")))
                .andExpect(status().isOk());
        var events = lineEvents("SCHEDULE_CHANGED");
        assertThat(events).hasSize(previous + 1);
        JsonNode change = events.getLast();
        assertThat(change.path("correlationId").asText()).isEqualTo("rf053-schedule");
        assertThat(change.path("plannedTripIds").get(0).asText()).isEqualTo(trip.toString());
        assertThat(change.path("occurrenceImpact").findValuesAsText("dayOfWeek"))
                .containsExactlyInAnyOrder("MONDAY", "TUESDAY");
        assertThat(change.path("stopIds").toString()).contains(firstStop.toString(), lastStop.toString());
    }

    @Test
    void updateSchedule_rolledBackTransaction_preservesPublicDataAndOutbox() throws Exception {
        UUID schedule = createSchedule();
        int previous = lineEvents("SCHEDULE_CHANGED").size();
        new TransactionTemplate(transactions).executeWithoutResult(status -> {
            timetable.updateSchedule(line, schedule, new UpdateSchedule("Rolled back", null, null, null));
            status.setRollbackOnly();
        });

        assertThat(lineEvents("SCHEDULE_CHANGED")).hasSize(previous);
        mvc.perform(get(PUBLIC_LINES + "/" + line + "/schedules/" + schedule))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("RF049 timetable"));
    }

    @Test
    void updateSchedule_legacyPathValidatesParentAndUsesTheSameEvent() throws Exception {
        UUID schedule = createSchedule();
        UUID otherLine = jdbc.queryForObject("INSERT INTO lines (name) VALUES ('RF053 other line') RETURNING id",
                UUID.class);
        int previous = lineEvents("SCHEDULE_CHANGED").size();

        mvc.perform(staffJson(patch(PUBLIC_LINES + "/" + otherLine + "/schedules/" + schedule),
                        Map.of("name", "Wrong parent"))).andExpect(status().isNotFound());
        assertThat(lineEvents("SCHEDULE_CHANGED")).hasSize(previous);
        mvc.perform(get(PUBLIC_LINES + "/" + line + "/schedules/" + schedule))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("RF049 timetable"));

        mvc.perform(staffJson(patch(PUBLIC_LINES + "/" + line + "/schedules/" + schedule),
                        Map.of("name", "Revised schedule")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Revised schedule"));
        assertThat(lineEvents("SCHEDULE_CHANGED")).hasSize(previous + 1);
    }

    @Test
    void updateTrip_draftActivationAndRetirement_emitsOnlyEffectiveChanges() throws Exception {
        UUID schedule = createSchedule();
        int previous = lineEvents("SCHEDULE_CHANGED").size();
        var draft = new HashMap<>(tripBody("RF053 draft"));
        draft.put("isActive", false);
        UUID trip = createdId(post(trips(schedule)), draft);
        String route = trips(schedule) + "/" + trip;

        mvc.perform(staffJson(patch(route), Map.of("tripNumber", "RF053 revised draft")))
                .andExpect(status().isOk());
        assertThat(lineEvents("SCHEDULE_CHANGED")).hasSize(previous);

        for (boolean active : List.of(true, false)) {
            mvc.perform(staffJson(patch(route), Map.of("isActive", active))).andExpect(status().isOk());
        }

        var events = lineEvents("SCHEDULE_CHANGED");
        assertThat(events).hasSize(previous + 2);
        var changes = events.subList(previous, events.size());
        assertThat(changes).allSatisfy(event ->
                assertThat(event.path("plannedTripIds").get(0).asText()).isEqualTo(trip.toString()));
    }

    @Test
    void updateDisruption_retargetAndRepeatedResolution_recordsEachEffectiveChange() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createTrip(schedule);
        UUID otherLine = jdbc.queryForObject("INSERT INTO lines (name) VALUES ('RF053 disruption line') RETURNING id",
                UUID.class);
        String path = "/api/v1/disruptions";
        UUID disruption = createdId(post(path), Map.of(
                "type", "DELAY", "scopeType", "LINE", "lineId", line, "message", "RF053 disruption"));
        mvc.perform(staffJson(patch(path + "/" + disruption), Map.of("lineId", otherLine)))
                .andExpect(status().isOk());
        mvc.perform(staffJson(patch(path + "/" + disruption), Map.of("lineId", otherLine)))
                .andExpect(status().isOk());

        assertThat(lineEvents("DISRUPTION_CREATED")).singleElement().satisfies(event ->
                assertThat(event.path("plannedTripIds").toString()).contains(trip.toString()));
        assertThat(lineEvents("DISRUPTION_UPDATED")).singleElement().satisfies(event ->
                assertThat(event.path("lineIds").toString()).contains(line.toString(), otherLine.toString()));

        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(staffJson(post(path + "/" + disruption + "/resolve"), Map.of()))
                    .andExpect(status().isOk());
        }
        assertThat(jdbc.queryForObject("""
                SELECT count(*) FROM event_outbox WHERE event_type = 'DISRUPTION_RESOLVED'
                    AND payload->>'sourceId' = ?
                """, Long.class, disruption.toString())).isEqualTo(1);
    }

    @Test
    void createDisruption_overnightTrips_usesDeparturesWithOverlappingTimes() throws Exception {
        UUID schedule = createSchedule();
        UUID overlapping = createNightTrip(schedule, "Overnight arrival", "00:30");
        UUID arrived = createNightTrip(schedule, "Early arrival", "00:03");
        ZoneId lisbon = ZoneId.of("Europe/Lisbon");
        LocalDate monday = LocalDate.now(lisbon).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        LocalDate tuesday = monday.plusDays(1);

        createdId(post("/api/v1/disruptions"), Map.of(
                "type", "DELAY", "scopeType", "LINE", "lineId", line, "message", "Night disruption",
                "startTime", tuesday.atTime(0, 5).atZone(lisbon).toInstant(),
                "endTime", tuesday.atTime(0, 10).atZone(lisbon).toInstant()));

        assertThat(lineEvents("DISRUPTION_CREATED")).singleElement().satisfies(event -> {
            assertThat(event.path("plannedTripIds").toString()).contains(overlapping.toString(), arrived.toString());
            assertThat(event.path("occurrenceImpact")).singleElement().satisfies(impact -> {
                assertThat(impact.path("plannedTripId").asText()).isEqualTo(overlapping.toString());
                assertThat(impact.path("dayOfWeek").asText()).isEqualTo("MONDAY");
                assertThat(impact.path("fromDate").asText()).isEqualTo(monday.toString());
                assertThat(impact.path("throughDate").asText()).isEqualTo(monday.toString());
            });
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trip_occurrences WHERE planned_trip_id IN (?, ?)",
                Long.class, overlapping, arrived)).isZero();
    }

    @Test
    void createDisruption_openEndedWindow_preservesFirstOverlappingServiceDate() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createNightTrip(schedule, "Early arrival", "00:03");
        ZoneId lisbon = ZoneId.of("Europe/Lisbon");
        LocalDate monday = LocalDate.now(lisbon).with(TemporalAdjusters.next(DayOfWeek.MONDAY));

        createdId(post("/api/v1/disruptions"), Map.of(
                "type", "DELAY", "scopeType", "TRIPS", "plannedTripId", trip, "message", "Open disruption",
                "startTime", monday.plusDays(1).atTime(0, 5).atZone(lisbon).toInstant()));

        JsonNode event = lineEvents("DISRUPTION_CREATED").getFirst();
        assertThat(event.path("occurrenceImpact")).singleElement().satisfies(impact -> {
            assertThat(impact.path("plannedTripId").asText()).isEqualTo(trip.toString());
            assertThat(impact.path("fromDate").asText()).isEqualTo(monday.plusWeeks(1).toString());
            assertThat(impact.path("throughDate").isNull()).isTrue();
        });
    }

    private List<JsonNode> lineEvents(String type) {
        return jdbc.query("""
                SELECT payload FROM event_outbox
                WHERE event_type = ? AND (payload->>'lineId' = ? OR jsonb_exists(payload->'lineIds', ?))
                ORDER BY created_at, id
                """, (row, index) -> {
                    try {
                        return json.readTree(row.getString("payload"));
                    } catch (java.io.IOException exception) {
                        throw new IllegalStateException(exception);
                    }
                }, type, line.toString(), line.toString());
    }

    @Test
    void timetable_guestAndPassengerReceiveUnauthorizedAndForbidden_staffCanRead() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createTrip(schedule);
        String passenger = tokens.generateToken(newUser("passenger"));
        var requests = List.of(get(schedules()), post(schedules()), patch(schedules() + "/" + schedule),
                get(trips(schedule)), post(trips(schedule)), patch(trips(schedule) + "/" + trip));
        for (var request : requests) {
            mvc.perform(request).andExpect(status().isUnauthorized());
            mvc.perform(authorize(request, passenger)).andExpect(status().isForbidden());
        }
        mvc.perform(authorize(get(schedules()), staffToken)).andExpect(status().isOk());
        mvc.perform(authorize(get(trips(schedule)), staffToken)).andExpect(status().isOk());
    }

    @Test
    void listLineTrips_historicalParentsAndTrips_returnsReferencesWithEffectiveState() throws Exception {
        UUID schedule = createSchedule();
        UUID activeTrip = createTrip(schedule);
        UUID retiredTrip = createdId(post(trips(schedule)), tripBody("RF052-2"));
        UUID retiredSchedule = createdId(post(schedules()), Map.of("name", "RF052 retired schedule",
                "dayOfWeek", "TUESDAY", "operationalCondition", "NORMAL"));
        UUID tripOnRetiredSchedule = createTrip(retiredSchedule);
        mvc.perform(staffJson(patch(trips(schedule) + "/" + retiredTrip), Map.of("isActive", false)))
                .andExpect(status().isOk());
        mvc.perform(staffJson(patch(schedules() + "/" + retiredSchedule), Map.of("isActive", false)))
                .andExpect(status().isOk());

        String path = STAFF_LINES + "/" + line + "/planned-trips";
        mvc.perform(authorize(get(path), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(activeTrip.toString()))
                .andExpect(jsonPath("$[0].label").value("RF049 timetable — Trip RF049-1 (OUTBOUND)"))
                .andExpect(jsonPath("$[0].isActive").value(true))
                .andExpect(jsonPath("$[1].id").value(retiredTrip.toString()))
                .andExpect(jsonPath("$[1].isActive").value(false))
                .andExpect(jsonPath("$[2].id").value(tripOnRetiredSchedule.toString()))
                .andExpect(jsonPath("$[2].isActive").value(false));

        mvc.perform(staffJson(patch(STAFF_LINES + "/" + line), Map.of("isActive", false)))
                .andExpect(status().isOk());
        mvc.perform(authorize(get(path), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].isActive").value(false));
    }

    @Test
    void listLineTrips_guestsPassengersAndUnknownLines_enforcesAccessAndDistinguishesEmptyLine() throws Exception {
        String path = STAFF_LINES + "/" + line + "/planned-trips";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(authorize(get(path), tokens.generateToken(newUser("passenger"))))
                .andExpect(status().isForbidden());
        mvc.perform(authorize(get(path), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(authorize(get(STAFF_LINES + "/" + UUID.randomUUID() + "/planned-trips"), staffToken))
                .andExpect(status().isNotFound());
        mvc.perform(authorize(get(STAFF_LINES + "/invalid/planned-trips"), staffToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateTrip_invalidParentOrStopOrder_preservesPublishedTrip() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createTrip(schedule);
        UUID unrelatedSchedule = createSchedule();
        UUID outsideRoute = createStop("RF049 outside route");
        String item = trips(schedule) + "/" + trip;
        var wrongLine = schedules().replace(line.toString(), UUID.randomUUID().toString());
        mvc.perform(authorize(get(wrongLine + "/" + schedule + "/planned-trips"), staffToken))
                .andExpect(status().isNotFound());
        mvc.perform(staffJson(patch(trips(unrelatedSchedule) + "/" + trip), Map.of("isActive", false)))
                .andExpect(status().isNotFound());
        for (var invalid : List.of(
                List.of(stopTime(outsideRoute, "08:00")),
                List.of(stopTime(lastStop, "08:00"), stopTime(firstStop, "08:10")),
                List.of(stopTime(firstStop, "08:00"), stopTime(firstStop, "08:10")))) {
            mvc.perform(staffJson(patch(item), Map.of("stopTimes", invalid)))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.error.code").value("INVALID_STOP_SEQUENCE"));
        }
        mvc.perform(staffJson(patch(item), Map.of("direction", "INBOUND")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(staffJson(patch(item), Map.of("stopTimes", List.of(stopTime(firstStop, "24:02")))))
                .andExpect(status().isBadRequest());
        mvc.perform(staffJson(post(trips(schedule)), tripBody("RF049-1")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("TRIP_NUMBER_CONFLICT"));
        mvc.perform(authorize(get(trips(schedule)), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].direction").value("OUTBOUND"))
                .andExpect(jsonPath("$[0].stopTimes[0].stopId").value(firstStop.toString()));
    }

    @Test
    void updateTrip_legacyInboundTimeEdit_preservesStopSequenceAndVisitIdentity() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = jdbc.queryForObject("""
                INSERT INTO planned_trips (schedule_id, trip_number, direction)
                VALUES (?, 'RF049 legacy inbound', 'INBOUND') RETURNING id
                """, UUID.class, schedule);
        jdbc.update("""
                INSERT INTO daily_occurrences (planned_trip_id, stop_id, expected_time, sequence_number)
                VALUES (?, ?, TIME '08:00:00', 1), (?, ?, TIME '08:10:00', 2)
                """, trip, firstStop, trip, lastStop);
        List<UUID> visits = visitIds(trip);
        mvc.perform(staffJson(patch(trips(schedule) + "/" + trip), Map.of("stopTimes",
                List.of(stopTime(firstStop, "08:04"), stopTime(lastStop, "08:14")))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(trip.toString()));
        assertThat(visitIds(trip)).containsExactlyElementsOf(visits);
        mvc.perform(authorize(get(trips(schedule)), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].stopTimes[0].stopId").value(firstStop.toString()))
                .andExpect(jsonPath("$[0].stopTimes[0].expectedTime").value("08:04:00"));
    }

    @Test
    void timetable_deactivateTripOrSchedule_hidesServiceAndPreservesHistory() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createTrip(schedule);
        String item = trips(schedule) + "/" + trip;
        LocalDate date = LocalDate.of(2099, 1, 1);
        UUID occurrence = occupancy.resolveOrCreateOccurrence(trip, date).id();
        occupancy.recordAcceptedValidation(occurrence, UUID.randomUUID());
        jdbc.update("""
                INSERT INTO disruptions (type, message, scope_type, planned_trip_id, created_by)
                VALUES ('DELAY', 'RF049 trip delay', 'TRIPS', ?, ?)
                """, trip, staffUser.getId());

        String publicLine = PUBLIC_LINES + "/" + line;
        mvc.perform(get(publicLine)).andExpect(status().isOk())
                .andExpect(jsonPath("$.operationalState").value("DELAYED"));
        String networkOrder = STAFF_LINES + "/" + line + "/stops";
        var reversed = Map.of("stopIds", List.of(lastStop, firstStop));
        mvc.perform(staffJson(put(networkOrder), reversed)).andExpect(status().isConflict());
        mvc.perform(staffJson(patch(item), Map.of("isActive", false)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(false));
        mvc.perform(get(publicLine)).andExpect(status().isOk())
                .andExpect(jsonPath("$.operationalState").value("NORMAL"));
        mvc.perform(get(publicLine + "/schedules/full")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].plannedTrips.length()").value(0));
        mvc.perform(get(publicLine + "/schedules/" + schedule)).andExpect(status().isOk())
                .andExpect(jsonPath("$.plannedTrips.length()").value(0));
        mvc.perform(get(publicLine + "/trip-occupancy").param("serviceDate", date.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.trips.length()").value(0));
        mvc.perform(authorize(get(publicLine + "/staff/trip-occupancy").param("serviceDate", date.toString()), staffToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.trips.length()").value(0));
        mvc.perform(authorize(get(trips(schedule)), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isActive").value(false));
        mvc.perform(staffJson(put(networkOrder), reversed)).andExpect(status().isOk());
        mvc.perform(staffJson(patch(item), Map.of("isActive", true))).andExpect(status().isUnprocessableEntity());
        mvc.perform(staffJson(put(networkOrder), Map.of("stopIds", List.of(firstStop, lastStop))))
                .andExpect(status().isOk());
        mvc.perform(staffJson(patch(item), Map.of("isActive", true))).andExpect(status().isOk());

        mvc.perform(staffJson(patch(schedules() + "/" + schedule), Map.of("isActive", false)))
                .andExpect(status().isOk());
        mvc.perform(get(publicLine + "/schedules/" + schedule)).andExpect(status().isNotFound());
        mvc.perform(authorize(get(trips(schedule)), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isActive").value(true));
        mvc.perform(authorize(get(schedules()), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isActive").value(false));
        assertThat(occupancy.resolveOrCreateOccurrence(trip, date).id()).isEqualTo(occurrence);
        assertThat(occupancy.getOccupancy(occurrence)).isEqualTo(1);
        mvc.perform(staffJson(patch(schedules() + "/" + schedule), Map.of("isActive", true)))
                .andExpect(status().isOk());
        jdbc.update("UPDATE disruptions SET status = 'RESOLVED', resolved_at = now() WHERE planned_trip_id = ?", trip);
        jdbc.update("""
                INSERT INTO disruptions (type, message, scope_type, line_id, created_by)
                VALUES ('DIVERSION', 'RF049 line diversion', 'LINE', ?, ?)
                """, line, staffUser.getId());
        mvc.perform(get(publicLine)).andExpect(status().isOk())
                .andExpect(jsonPath("$.operationalState").value("DIVERTED"));
    }

    @Test
    void resolveScheduledOccurrence_retiredTrip_rejectsNewValidationAndKeepsOccupancy() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createTrip(schedule);
        LocalDate serviceDate = LocalDate.of(2026, 12, 7);
        String endpoint = "/api/v1/trip-occurrences/" + trip + "/" + serviceDate;
        var active = mvc.perform(authorize(put(endpoint), staffToken)).andExpect(status().isOk())
                .andReturn().getResponse();
        UUID occurrence = UUID.fromString(json.readTree(active.getContentAsString()).get("occurrenceId").asText());
        occupancy.recordAcceptedValidation(occurrence, UUID.randomUUID());

        mvc.perform(staffJson(patch(trips(schedule) + "/" + trip), Map.of("isActive", false)))
                .andExpect(status().isOk());

        mvc.perform(authorize(put(endpoint), staffToken)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TRIP_NOT_SCHEDULED"));
        assertThat(occupancy.getOccupancy(occurrence)).isEqualTo(1);
    }

    @Test
    void updateCapacity_existingOperation_updatesStaffAndPublicViewsWithFullStatus() throws Exception {
        UUID schedule = createSchedule();
        UUID trip = createTrip(schedule);
        LocalDate date = LocalDate.of(2099, 1, 1);
        UUID occurrence = occupancy.resolveOrCreateOccurrence(trip, date).id();
        occupancy.recordAcceptedValidation(occurrence, UUID.randomUUID());
        String publicLine = PUBLIC_LINES + "/" + line;
        mvc.perform(staffJson(put(publicLine + "/schedules/" + schedule + "/planned-trips/" + trip + "/capacity"),
                Map.of("capacity", 1))).andExpect(status().isOk());
        mvc.perform(authorize(get(trips(schedule)), staffToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].capacity").value(1));
        mvc.perform(get(publicLine + "/trip-occupancy").param("serviceDate", date.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.trips[0].full").value(true));
    }

    @Test
    void timetable_concurrentRouteAndTripWrites_keepsRouteAndTripsCompatible() throws Exception {
        UUID schedule = createSchedule();
        String path = STAFF_LINES + "/" + line + "/stops";
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var changeRoute = executor.submit(() -> {
                start.await();
                return mvc.perform(staffJson(put(path), Map.of("stopIds", List.of(lastStop, firstStop))))
                        .andReturn().getResponse().getStatus();
            });
            var addTrip = executor.submit(() -> {
                start.await();
                return mvc.perform(staffJson(post(trips(schedule)), tripBody("RF049-CONCURRENT")))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();
            int routeStatus = changeRoute.get(15, TimeUnit.SECONDS);
            int tripStatus = addTrip.get(15, TimeUnit.SECONDS);
            if (tripStatus == 201) {
                assertThat(routeStatus).isEqualTo(409);
            } else {
                assertThat(routeStatus).isEqualTo(200);
                assertThat(tripStatus).isEqualTo(422);
            }
        }
    }

    @Test
    void migration_upgradeFromV18_defaultActiveAndPreservesDatedOccurrence() {
        String schema = "rf049_upgrade";
        String url = POSTGRES.getJdbcUrl();
        Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(schema).target("18").load().migrate();
        JdbcTemplate legacy = new JdbcTemplate(new DriverManagerDataSource(
                url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema,
                POSTGRES.getUsername(), POSTGRES.getPassword()));
        UUID trip = legacy.queryForObject("SELECT id FROM planned_trips ORDER BY id LIMIT 1", UUID.class);
        UUID occurrence = legacy.queryForObject("""
                INSERT INTO trip_occurrences (planned_trip_id, service_date)
                VALUES (?, DATE '2099-01-01') RETURNING id
                """, UUID.class, trip);
        Flyway upgraded = Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(schema).target("19").load();
        assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(legacy.queryForObject("SELECT is_active FROM planned_trips WHERE id = ?", Boolean.class, trip)).isTrue();
        assertThat(legacy.queryForObject("SELECT planned_trip_id FROM trip_occurrences WHERE id = ?",
                UUID.class, occurrence)).isEqualTo(trip);
    }

    private UUID createStop(String name) {
        return jdbc.queryForObject("""
                INSERT INTO stops (name, latitude, longitude) VALUES (?, 38.72, -9.15) RETURNING id
                """, UUID.class, name);
    }

    private UUID createSchedule() throws Exception {
        return createdId(post(schedules()), Map.of("name", "RF049 timetable", "dayOfWeek", "MONDAY",
                "operationalCondition", "NORMAL"));
    }

    private UUID createTrip(UUID schedule) throws Exception {
        return createdId(post(trips(schedule)), tripBody("RF049-1"));
    }

    private UUID createNightTrip(UUID schedule, String number, String arrivalTime) throws Exception {
        return createdId(post(trips(schedule)), Map.of("tripNumber", number, "direction", "OUTBOUND", "capacity", 42,
                "stopTimes", List.of(stopTime(firstStop, "23:50"), stopTime(lastStop, arrivalTime))));
    }

    private Map<String, Object> tripBody(String number) {
        return Map.of("tripNumber", number, "direction", "OUTBOUND", "capacity", 42,
                "stopTimes", List.of(stopTime(firstStop, "08:00"), stopTime(lastStop, "08:10")));
    }

    private List<UUID> visitIds(UUID trip) {
        return jdbc.queryForList("""
                SELECT id FROM daily_occurrences WHERE planned_trip_id = ? ORDER BY sequence_number
                """, UUID.class, trip);
    }

    private String schedules() {
        return STAFF_LINES + "/" + line + "/schedules";
    }

    private String trips(UUID schedule) {
        return schedules() + "/" + schedule + "/planned-trips";
    }

    private static Map<String, Object> stopTime(UUID stop, String time) {
        return Map.of("stopId", stop, "expectedTime", time);
    }

    private UUID createdId(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        String response = mvc.perform(staffJson(request, body)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(response).get("id").asText());
    }

    private MockHttpServletRequestBuilder staffJson(MockHttpServletRequestBuilder request, Map<String, ?> body)
            throws Exception {
        return authorize(request, staffToken).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
    }

    private static MockHttpServletRequestBuilder authorize(MockHttpServletRequestBuilder request, String jwt) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt);
    }

    private User newUser(String role) {
        return users.save(new User(role + UUID.randomUUID() + "@example.test", "unused-hash", "Timetable test", role));
    }
}

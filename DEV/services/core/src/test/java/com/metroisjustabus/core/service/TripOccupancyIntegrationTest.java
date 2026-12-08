package com.metroisjustabus.core.service;

import com.metroisjustabus.core.domain.TripOccurrence;
import com.metroisjustabus.core.domain.TripOccupancyStatus;
import com.metroisjustabus.core.exception.ResourceNotFoundException;
import com.metroisjustabus.core.exception.ValidationOccurrenceConflictException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest
class TripOccupancyIntegrationTest {

    private static final UUID SEEDED_LINE = UUID.fromString("660e8400-e29b-41d4-a716-446655440000");
    private static final UUID SEEDED_SCHEDULE = UUID.fromString("770e8400-e29b-41d4-a716-446655440000");
    private static final UUID SEEDED_STOP = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
    private static final LocalDate SERVICE_DATE = LocalDate.of(2026, 11, 30);
    private static final String MIGRATED_SCHEMA = "rf034_upgrade";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private TripOccupancyService occupancy;

    @Autowired
    private PlannedTripCapacityService capacity;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Flyway flyway;

    @Test
    void getOccupancy_distinctAcceptedValidations_increasesFromZeroToTwo() {
        TripOccurrence occurrence = occupancy.resolveOrCreateOccurrence(seedTrip(jdbc), SERVICE_DATE);

        assertThat(occupancy.getOccupancy(occurrence.id())).isZero();
        assertThat(occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID())).isTrue();
        assertThat(occupancy.getOccupancy(occurrence.id())).isEqualTo(1);
        assertThat(occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID())).isTrue();
        assertThat(occupancy.getOccupancy(occurrence.id())).isEqualTo(2);
    }

    @Test
    void resolveOrCreateOccurrence_tripCrossingMidnight_keepsTheExplicitDepartureDate() {
        UUID tripId = seedTrip(jdbc);
        var departure = SERVICE_DATE.atTime(23, 55);
        var validationTime = departure.plusMinutes(10);
        TripOccurrence evening = occupancy.resolveOrCreateOccurrence(tripId, departure.toLocalDate());
        TripOccurrence nextDay = occupancy.resolveOrCreateOccurrence(tripId, validationTime.toLocalDate());

        // The caller uses the planned start date even if a validation occurs the next day.
        TripOccurrence afterMidnight = occupancy.resolveOrCreateOccurrence(tripId, departure.toLocalDate());
        occupancy.recordAcceptedValidation(afterMidnight.id(), UUID.randomUUID());

        assertThat(afterMidnight).isEqualTo(evening);
        assertThat(afterMidnight.serviceDate()).isEqualTo(SERVICE_DATE);
        assertThat(nextDay.id()).isNotEqualTo(evening.id());
        assertThat(occupancy.getOccupancy(evening.id())).isEqualTo(1);
        assertThat(occupancy.getOccupancy(nextDay.id())).isZero();
    }

    @Test
    void recordAcceptedValidation_replayOrConflictingOccurrence_preservesBothCounts() {
        TripOccurrence original = occupancy.resolveOrCreateOccurrence(seedTrip(jdbc), SERVICE_DATE);
        TripOccurrence otherTrip = occupancy.resolveOrCreateOccurrence(seedTrip(jdbc), SERVICE_DATE);
        UUID validationId = UUID.randomUUID();
        occupancy.recordAcceptedValidation(original.id(), validationId);

        assertThat(occupancy.recordAcceptedValidation(original.id(), validationId)).isFalse();
        assertThatThrownBy(() -> occupancy.recordAcceptedValidation(otherTrip.id(), validationId))
                .isInstanceOf(ValidationOccurrenceConflictException.class);
        assertThat(occupancy.getOccupancy(original.id())).isEqualTo(1);
        assertThat(occupancy.getOccupancy(otherTrip.id())).isZero();
    }

    @Test
    void resolveOrRecordOrRead_unknownIds_rejectsWithoutCreatingRecords() {
        UUID unknown = UUID.randomUUID();
        UUID validation = UUID.randomUUID();
        UUID recordedValidation = UUID.randomUUID();
        TripOccurrence existing = occupancy.resolveOrCreateOccurrence(seedTrip(jdbc), SERVICE_DATE);
        occupancy.recordAcceptedValidation(existing.id(), recordedValidation);

        assertThatThrownBy(() -> occupancy.resolveOrCreateOccurrence(unknown, SERVICE_DATE))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> occupancy.recordAcceptedValidation(unknown, validation))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> occupancy.recordAcceptedValidation(unknown, recordedValidation))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> occupancy.getOccupancy(unknown))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThat(occupancy.getOccupancy(existing.id())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM trip_occurrences WHERE planned_trip_id = ?",
                Long.class, unknown)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM trip_occupancy_validations WHERE id = ?",
                Long.class, validation)).isZero();
    }

    @Test
    void resolveAndRecord_concurrentRequests_deduplicatesOccurrencesAndValidations() throws Exception {
        UUID tripId = seedTrip(jdbc);
        List<TripOccurrence> resolved = concurrently(6,
                index -> occupancy.resolveOrCreateOccurrence(tripId, SERVICE_DATE));
        TripOccurrence occurrence = resolved.getFirst();
        assertThat(resolved).containsOnly(occurrence);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM trip_occurrences WHERE planned_trip_id = ?",
                Long.class, tripId)).isEqualTo(1);

        List<UUID> validationIds = List.of(UUID.randomUUID(), UUID.randomUUID());
        List<Boolean> inserted = concurrently(6, index ->
                occupancy.recordAcceptedValidation(occurrence.id(), validationIds.get(index % validationIds.size())));
        assertThat(inserted).filteredOn(Boolean::booleanValue).hasSize(2);
        assertThat(occupancy.getOccupancy(occurrence.id())).isEqualTo(2);
    }

    @Test
    void migration_freshPostgres_appliesV19AndValidatesHistory() {
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("19");
        flyway.validate();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }

    @Test
    void migration_upgradeFromV15_preservesCapacityAndPlannedStopTimes() {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(MIGRATED_SCHEMA).target("15").load().migrate();
        String url = POSTGRES.getJdbcUrl();
        JdbcTemplate legacy = new JdbcTemplate(new DriverManagerDataSource(
                url + (url.contains("?") ? "&" : "?") + "currentSchema=" + MIGRATED_SCHEMA,
                POSTGRES.getUsername(), POSTGRES.getPassword()));
        UUID tripId = seedTrip(legacy);
        legacy.update("""
                INSERT INTO daily_occurrences (planned_trip_id, stop_id, expected_time, sequence_number)
                VALUES (?, ?, TIME '08:15:00', 1)
                """, tripId, SEEDED_STOP);

        Flyway latest = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(MIGRATED_SCHEMA).target("16").load();
        assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("16");
        assertThat(legacy.queryForObject("SELECT capacity FROM planned_trips WHERE id = ?", Integer.class, tripId))
                .isEqualTo(48);
        assertThat(legacy.queryForObject("""
                SELECT expected_time FROM daily_occurrences WHERE planned_trip_id = ? AND stop_id = ?
                """, LocalTime.class, tripId, SEEDED_STOP)).isEqualTo(LocalTime.of(8, 15));
        assertThat(legacy.queryForObject("SELECT COUNT(*) FROM trip_occurrences", Long.class)).isZero();
    }

    @Test
    void migration_upgradeFromMainV17_preservesOperationalData() {
        String schema = "staff_upgrade_from_main";
        String url = POSTGRES.getJdbcUrl();
        Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(schema).target("17").load().migrate();
        JdbcTemplate legacy = new JdbcTemplate(new DriverManagerDataSource(
                url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema,
                POSTGRES.getUsername(), POSTGRES.getPassword()));
        UUID trip = seedTrip(legacy);
        UUID routeStop = legacy.queryForObject("""
                SELECT stop_id FROM line_stops WHERE line_id = ? ORDER BY sequence_number LIMIT 1
                """, UUID.class, SEEDED_LINE);
        UUID occurrence = legacy.queryForObject("""
                INSERT INTO trip_occurrences (planned_trip_id, service_date) VALUES (?, ?) RETURNING id
                """, UUID.class, trip, SERVICE_DATE);
        UUID validation = UUID.randomUUID();
        legacy.update("INSERT INTO trip_occupancy_validations (id, occurrence_id) VALUES (?, ?)", validation, occurrence);
        UUID event = UUID.randomUUID();
        legacy.update("""
                INSERT INTO event_outbox (event_id, event_type, payload)
                VALUES (?, 'SCHEDULE_CHANGED', jsonb_build_object('eventId', CAST(? AS text)))
                """, event, event);

        Flyway latest = Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(schema).load();
        assertThat(latest.migrate().migrationsExecuted).isEqualTo(2);
        assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("19");
        latest.validate();
        assertThat(legacy.queryForObject("""
                SELECT stop_id FROM line_stops WHERE line_id = ? ORDER BY sequence_number LIMIT 1
                """, UUID.class, SEEDED_LINE)).isEqualTo(routeStop);
        assertThat(legacy.queryForObject("SELECT is_active FROM stops WHERE id = ?", Boolean.class, routeStop))
                .isTrue();
        assertThat(legacy.queryForMap("SELECT capacity, is_active FROM planned_trips WHERE id = ?", trip))
                .containsEntry("capacity", 48).containsEntry("is_active", true);
        assertThat(legacy.queryForObject("SELECT service_date FROM trip_occurrences WHERE id = ?",
                LocalDate.class, occurrence)).isEqualTo(SERVICE_DATE);
        assertThat(legacy.queryForObject("SELECT occurrence_id FROM trip_occupancy_validations WHERE id = ?",
                UUID.class, validation)).isEqualTo(occurrence);
        assertThat(legacy.queryForObject("SELECT payload->>'eventId' FROM event_outbox WHERE event_id = ?",
                String.class, event)).isEqualTo(event.toString());
    }

    @Test
    void getOccupancy_capacityChangeOrParentDeletion_preservesRecordedValidation() {
        UUID tripId = seedTrip(jdbc);
        TripOccurrence occurrence = occupancy.resolveOrCreateOccurrence(tripId, SERVICE_DATE);
        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());
        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());

        jdbc.update("UPDATE planned_trips SET capacity = 1 WHERE id = ?", tripId);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM planned_trips WHERE id = ?", tripId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM trip_occurrences WHERE id = ?", occurrence.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(occupancy.getOccupancy(occurrence.id())).isEqualTo(2);
    }

    @Test
    void getOccupancyStatus_atConfiguredLimit_reportsFull() {
        TripOccurrence occurrence = occupancy.resolveOrCreateOccurrence(seedTrip(jdbc, 1), SERVICE_DATE);
        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());

        assertStatus(occurrence, 1, 1, true);
    }

    @Test
    void getOccupancyStatus_belowAndAboveCapacity_reportsTheCurrentState() {
        TripOccurrence occurrence = occupancy.resolveOrCreateOccurrence(seedTrip(jdbc, 2), SERVICE_DATE);
        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());
        assertStatus(occurrence, 2, 1, false);

        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());
        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());
        assertStatus(occurrence, 2, 3, true);
    }

    @Test
    void getOccupancyStatus_unconfiguredCapacityWithValidations_doesNotReportFull() {
        TripOccurrence occurrence = occupancy.resolveOrCreateOccurrence(seedTrip(jdbc, 0), SERVICE_DATE);
        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());

        assertStatus(occurrence, 0, 1, false);
    }

    @Test
    void getOccupancyStatus_capacityRaisedAndLowered_recalculatesWithoutChangingOccupancy() {
        UUID trip = seedTrip(jdbc, 2);
        TripOccurrence occurrence = occupancy.resolveOrCreateOccurrence(trip, SERVICE_DATE);
        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());
        occupancy.recordAcceptedValidation(occurrence.id(), UUID.randomUUID());
        assertStatus(occurrence, 2, 2, true);

        capacity.updateCapacity(SEEDED_LINE, SEEDED_SCHEDULE, trip, 3);
        assertStatus(occurrence, 3, 2, false);

        capacity.updateCapacity(SEEDED_LINE, SEEDED_SCHEDULE, trip, 1);
        assertStatus(occurrence, 1, 2, true);
    }

    @Test
    void getOccupancyStatus_sameTripOnDifferentDates_reportsFullIndependently() {
        UUID trip = seedTrip(jdbc, 1);
        TripOccurrence first = occupancy.resolveOrCreateOccurrence(trip, SERVICE_DATE);
        TripOccurrence second = occupancy.resolveOrCreateOccurrence(trip, SERVICE_DATE.plusDays(1));
        occupancy.recordAcceptedValidation(first.id(), UUID.randomUUID());

        assertStatus(first, 1, 1, true);
        assertStatus(second, 1, 0, false);
    }

    @Test
    void getOccupancyStatus_unknownOccurrence_returnsNotFound() {
        assertThatThrownBy(() -> occupancy.getOccupancyStatus(UUID.randomUUID()))
                .isInstanceOfSatisfying(ResourceNotFoundException.class,
                        failure -> assertThat(failure.getErrorCode()).isEqualTo("TRIP_OCCURRENCE_NOT_FOUND"));
    }

    private void assertStatus(TripOccurrence occurrence, int capacityValue, long count, boolean full) {
        TripOccupancyStatus status = occupancy.getOccupancyStatus(occurrence.id());
        assertThat(status).isEqualTo(new TripOccupancyStatus(occurrence.id(), capacityValue, count));
        assertThat(status.full()).isEqualTo(full);
    }

    private static UUID seedTrip(JdbcTemplate target) {
        return seedTrip(target, 48);
    }

    private static UUID seedTrip(JdbcTemplate target, int capacity) {
        UUID tripId = UUID.randomUUID();
        target.update("INSERT INTO planned_trips (id, schedule_id, trip_number, capacity) VALUES (?, ?, ?, ?)",
                tripId, SEEDED_SCHEDULE, tripId.toString(), capacity);
        return tripId;
    }

    private static <T> List<T> concurrently(int workers, IntFunction<T> action) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(workers);
        try (ExecutorService executor = Executors.newFixedThreadPool(workers)) {
            List<Future<T>> tasks = IntStream.range(0, workers)
                    .mapToObj(index -> executor.submit(() -> {
                        barrier.await(10, TimeUnit.SECONDS);
                        return action.apply(index);
                    })).toList();
            List<T> results = new ArrayList<>(workers);
            for (Future<T> task : tasks) {
                results.add(task.get(15, TimeUnit.SECONDS));
            }
            return results;
        }
    }
}

package com.metroisjustabus.core.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.metroisjustabus.core.domain.DisruptionHistoryEventType;
import com.metroisjustabus.core.domain.DisruptionScope;
import com.metroisjustabus.core.domain.DisruptionStatus;
import com.metroisjustabus.core.domain.DisruptionType;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.CreateDisruptionRequestDto;
import com.metroisjustabus.core.dto.DisruptionHistoryEntryDto;
import com.metroisjustabus.core.dto.DisruptionResponseDto;
import com.metroisjustabus.core.dto.UpdateDisruptionRequestDto;
import com.metroisjustabus.core.security.JwtTokenProvider;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration tests verifying RF-055 disruption history preservation on real PostgreSQL 16 + Flyway V18.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class DisruptionHistoryIntegrationTest {

    private static final UUID SEEDED_SCHEDULE = UUID.fromString("770e8400-e29b-41d4-a716-446655440000");
    private static final String UPGRADE_SCHEMA = "rf055_upgrade";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private DisruptionService disruptionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void updateAndResolveDisruption_multipleRevisions_preservesEveryPreviousSnapshot() {
        User staff = createUser("staff-history-" + UUID.randomUUID() + "@metro.pt", "staff");
        UUID lineId = seedLine("History Line " + UUID.randomUUID());

        DisruptionResponseDto created = disruptionService.createDisruption(
                new CreateDisruptionRequestDto(
                        DisruptionType.DELAY,
                        "Initial 10 min delay",
                        DisruptionScope.LINE,
                        lineId, null, null, null, null),
                staff.getId());

        disruptionService.updateDisruption(
                created.id(),
                new UpdateDisruptionRequestDto("Escalated to 25 min delay", null, null, null, null, null),
                staff.getId());

        Instant endEstimate = Instant.now().plusSeconds(3600);
        disruptionService.updateDisruption(
                created.id(),
                new UpdateDisruptionRequestDto("Expect recovery within 1h", null, null, null, null, endEstimate),
                staff.getId());

        disruptionService.resolveDisruption(created.id(), staff.getId());
        // Idempotent second resolve must NOT create a duplicate history revision.
        disruptionService.resolveDisruption(created.id(), staff.getId());

        List<DisruptionHistoryEntryDto> history = disruptionService.getDisruptionHistory(created.id());

        assertThat(history).hasSize(4);
        assertThat(history.get(0).version()).isEqualTo(1);
        assertThat(history.get(0).eventType()).isEqualTo(DisruptionHistoryEventType.CREATED);
        assertThat(history.get(0).message()).isEqualTo("Initial 10 min delay");
        assertThat(history.get(0).status()).isEqualTo(DisruptionStatus.ACTIVE);

        assertThat(history.get(1).version()).isEqualTo(2);
        assertThat(history.get(1).eventType()).isEqualTo(DisruptionHistoryEventType.UPDATED);
        assertThat(history.get(1).message()).isEqualTo("Escalated to 25 min delay");

        assertThat(history.get(2).version()).isEqualTo(3);
        assertThat(history.get(2).eventType()).isEqualTo(DisruptionHistoryEventType.UPDATED);
        assertThat(history.get(2).message()).isEqualTo("Expect recovery within 1h");
        assertThat(history.get(2).endTime()).isNotNull();

        assertThat(history.get(3).version()).isEqualTo(4);
        assertThat(history.get(3).eventType()).isEqualTo(DisruptionHistoryEventType.RESOLVED);
        assertThat(history.get(3).status()).isEqualTo(DisruptionStatus.RESOLVED);
        assertThat(history.get(3).resolvedAt()).isNotNull();
    }

    @Test
    void deleteParentOrHistory_withRecordedDisruptions_rejectsWithDataIntegrityViolation() {
        User staff = createUser("staff-fk-" + UUID.randomUUID() + "@metro.pt", "staff");
        UUID lineId = seedLine("Protected Line " + UUID.randomUUID());
        UUID tripId = seedPlannedTrip();

        DisruptionResponseDto lineDisruption = disruptionService.createDisruption(
                new CreateDisruptionRequestDto(
                        DisruptionType.CANCELLATION,
                        "Line outage",
                        DisruptionScope.LINE,
                        lineId, null, null, null, null),
                staff.getId());

        DisruptionResponseDto tripDisruption = disruptionService.createDisruption(
                new CreateDisruptionRequestDto(
                        DisruptionType.DIVERSION,
                        "Trip diverted",
                        DisruptionScope.TRIPS,
                        null, null, tripId, null, null),
                staff.getId());

        // Parent network entities with historical disruptions cannot be deleted (ON DELETE RESTRICT).
        assertThatThrownBy(() -> jdbc.update("DELETE FROM lines WHERE id = ?", lineId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM planned_trips WHERE id = ?", tripId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Disruptions and disruption_history records cannot be deleted or mutated.
        assertThatThrownBy(() -> jdbc.update("DELETE FROM disruptions WHERE id = ?", lineDisruption.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "DELETE FROM disruption_history WHERE disruption_id = ?", lineDisruption.id()))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE disruption_history SET message = 'tampered' WHERE disruption_id = ?",
                tripDisruption.id()))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(disruptionService.getDisruptionHistory(lineDisruption.id())).hasSize(1);
        assertThat(disruptionService.getDisruptionHistory(tripDisruption.id())).hasSize(1);
    }

    @Test
    void migration_upgradeFromV17_backfillsExistingDisruptionIntoHistory() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(UPGRADE_SCHEMA)
                .target("17")
                .load()
                .migrate();

        String url = POSTGRES.getJdbcUrl();
        JdbcTemplate legacy = new JdbcTemplate(new DriverManagerDataSource(
                url + (url.contains("?") ? "&" : "?") + "currentSchema=" + UPGRADE_SCHEMA,
                POSTGRES.getUsername(), POSTGRES.getPassword()));

        UUID staffId = UUID.randomUUID();
        UUID lineId = UUID.randomUUID();
        UUID disruptionId = UUID.randomUUID();
        legacy.update(
                "INSERT INTO users (id, email, password_hash, name, role) VALUES (?, ?, 'hash', 'Staff', 'staff')",
                staffId, "legacy-staff@metro.pt");
        legacy.update(
                "INSERT INTO lines (id, name, description) VALUES (?, 'Legacy Line', 'desc')",
                lineId);
        legacy.update("""
                INSERT INTO disruptions (id, type, message, scope_type, line_id, status, created_by)
                VALUES (?, 'DELAY', 'Pre-V18 disruption', 'LINE', ?, 'ACTIVE', ?)
                """, disruptionId, lineId, staffId);

        Flyway upgraded = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .defaultSchema(UPGRADE_SCHEMA)
                .load();
        assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(upgraded.info().current().getVersion().getVersion()).isEqualTo("18");

        String backfilledMsg = legacy.queryForObject(
                "SELECT message FROM disruption_history WHERE disruption_id = ? AND version = 1",
                String.class, disruptionId);
        String backfilledLineName = legacy.queryForObject(
                "SELECT line_name FROM disruption_history WHERE disruption_id = ? AND version = 1",
                String.class, disruptionId);
        assertThat(backfilledMsg).isEqualTo("Pre-V18 disruption");
        assertThat(backfilledLineName).isEqualTo("Legacy Line");
    }

    @Test
    void getDisruptionHistory_staffVsPassengerVsUnauthenticated_enforcesRbac() throws Exception {
        User staff = createUser("staff-rbac-" + UUID.randomUUID() + "@metro.pt", "staff");
        User passenger = createUser("passenger-rbac-" + UUID.randomUUID() + "@metro.pt", "passenger");
        UUID lineId = seedLine("RBAC Line " + UUID.randomUUID());

        DisruptionResponseDto created = disruptionService.createDisruption(
                new CreateDisruptionRequestDto(
                        DisruptionType.DELAY,
                        "Original RBAC message",
                        DisruptionScope.LINE,
                        lineId, null, null, null, null),
                staff.getId());

        String staffToken = jwtTokenProvider.generateToken(staff);
        String passengerToken = jwtTokenProvider.generateToken(passenger);

        mockMvc.perform(get("/api/v1/disruptions/" + created.id() + "/history"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/disruptions/" + created.id() + "/history")
                        .header("Authorization", "Bearer " + passengerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/disruptions/" + created.id() + "/history")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].version").value(1))
                .andExpect(jsonPath("$[0].eventType").value("CREATED"))
                .andExpect(jsonPath("$[0].message").value("Original RBAC message"));
    }

    private User createUser(String email, String role) {
        return userRepository.save(new User(email, "hash", "Test " + role, role));
    }

    private UUID seedLine(String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO lines (id, name, description) VALUES (?, ?, 'test')", id, name);
        return id;
    }

    private UUID seedPlannedTrip() {
        UUID tripId = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO planned_trips (id, schedule_id, trip_number, capacity) VALUES (?, ?, ?, 40)",
                tripId, SEEDED_SCHEDULE, "HIST-" + tripId.toString().substring(0, 8));
        return tripId;
    }
}

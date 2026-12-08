package com.metroisjustabus.core.staff;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.metroisjustabus.core.domain.DisruptionScope;
import com.metroisjustabus.core.domain.DisruptionType;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.dto.CreateDisruptionRequestDto;
import com.metroisjustabus.core.dto.DisruptionResponseDto;
import com.metroisjustabus.core.dto.UpdateDisruptionRequestDto;
import com.metroisjustabus.core.security.JwtTokenProvider;
import com.metroisjustabus.core.service.DisruptionService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * PostgreSQL Testcontainers integration tests for RF-056 staff disruption activity history.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class StaffHistoryIntegrationTest {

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
    private DisruptionService disruptionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void getDisruptionHistory_unauthenticated_returnsUnauthorized401() throws Exception {
        mockMvc.perform(get("/api/v1/staff/history/disruptions"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void getDisruptionHistory_passengerToken_returnsForbidden403() throws Exception {
        User passenger = createUser("passenger-rf056-" + UUID.randomUUID() + "@metro.pt", "passenger");
        String token = jwtTokenProvider.generateToken(passenger);

        mockMvc.perform(get("/api/v1/staff/history/disruptions")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void getOverview_staffToken_includesActivityHistorySection() throws Exception {
        User staff = createUser("staff-overview-rf056-" + UUID.randomUUID() + "@metro.pt", "staff");
        String token = jwtTokenProvider.generateToken(staff);

        mockMvc.perform(get("/api/v1/staff/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sections", hasItem("activity-history")));
    }

    @Test
    void getDisruptionHistory_staffToken_returnsOrderedAndFilterableRevisions() throws Exception {
        User staff = createUser("staff-rf056-" + UUID.randomUUID() + "@metro.pt", "staff");
        String token = jwtTokenProvider.generateToken(staff);
        UUID lineId = seedLine("RF056 Line " + UUID.randomUUID());

        Instant beforeFirst = Instant.now().minusSeconds(1);

        DisruptionResponseDto first = disruptionService.createDisruption(
                new CreateDisruptionRequestDto(
                        DisruptionType.DELAY,
                        "RF056 initial delay",
                        DisruptionScope.LINE,
                        lineId, null, null, null, null),
                staff.getId());
        disruptionService.updateDisruption(
                first.id(),
                new UpdateDisruptionRequestDto("RF056 escalated delay", null, null, null, null, null),
                staff.getId());
        disruptionService.resolveDisruption(first.id(), staff.getId());

        DisruptionResponseDto second = disruptionService.createDisruption(
                new CreateDisruptionRequestDto(
                        DisruptionType.DIVERSION,
                        "RF056 diversion",
                        DisruptionScope.LINE,
                        lineId, null, null, null, null),
                staff.getId());

        Instant afterSecond = Instant.now().plusSeconds(1);

        // Filter by disruptionId returns all 3 revisions of the first disruption, newest first
        mockMvc.perform(get("/api/v1/staff/history/disruptions")
                        .header("Authorization", "Bearer " + token)
                        .param("disruptionId", first.id().toString()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].eventType").value("RESOLVED"))
                .andExpect(jsonPath("$[0].version").value(3))
                .andExpect(jsonPath("$[1].eventType").value("UPDATED"))
                .andExpect(jsonPath("$[1].message").value("RF056 escalated delay"))
                .andExpect(jsonPath("$[2].eventType").value("CREATED"))
                .andExpect(jsonPath("$[2].message").value("RF056 initial delay"));

        // Filter by eventType + time window + limit across disruptions
        mockMvc.perform(get("/api/v1/staff/history/disruptions")
                        .header("Authorization", "Bearer " + token)
                        .param("eventType", "CREATED")
                        .param("from", beforeFirst.toString())
                        .param("to", afterSecond.toString())
                        .param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].disruptionId").value(second.id().toString()))
                .andExpect(jsonPath("$[0].eventType").value("CREATED"))
                .andExpect(jsonPath("$[0].message").value("RF056 diversion"));
    }

    @Test
    void getDisruptionHistory_invalidParameters_returnsBadRequest400() throws Exception {
        User staff = createUser("staff-invalid-rf056-" + UUID.randomUUID() + "@metro.pt", "staff");
        String token = jwtTokenProvider.generateToken(staff);
        Instant now = Instant.now();

        mockMvc.perform(get("/api/v1/staff/history/disruptions")
                        .header("Authorization", "Bearer " + token)
                        .param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/staff/history/disruptions")
                        .header("Authorization", "Bearer " + token)
                        .param("limit", "201"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/staff/history/disruptions")
                        .header("Authorization", "Bearer " + token)
                        .param("from", now.plusSeconds(60).toString())
                        .param("to", now.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/staff/history/disruptions")
                        .header("Authorization", "Bearer " + token)
                        .param("eventType", "NOT_AN_EVENT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/staff/history/disruptions")
                        .header("Authorization", "Bearer " + token)
                        .param("disruptionId", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    private User createUser(String email, String role) {
        return userRepository.save(new User(email, "$2a$12$dummyhashvalueforintegrationtestonly123456", "Test User", role));
    }

    private UUID seedLine(String name) {
        UUID lineId = UUID.randomUUID();
        jdbc.update("INSERT INTO lines (id, name, description) VALUES (?, ?, 'test')", lineId, name);
        return lineId;
    }
}

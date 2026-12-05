package com.metroisjustabus.core.staff;

import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.core.domain.User;
import com.metroisjustabus.core.domain.UserRepository;
import com.metroisjustabus.core.security.JwtTokenProvider;
import com.metroisjustabus.core.service.DisruptionService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class DisruptionWorkflowIntegrationTest {
    private static final String DISRUPTIONS = "/api/v1/disruptions";
    private static final String MESSAGE = "Original disruption message";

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
    @Autowired private DisruptionService disruptions;
    @Autowired private PlatformTransactionManager transactions;

    private String staffToken;

    @BeforeEach
    void authenticateStaff() {
        User staff = users.save(new User("staff-" + UUID.randomUUID() + "@example.test",
                "unused-hash", "Disruption test", "staff"));
        staffToken = tokens.generateToken(staff);
    }

    @Test
    void createDisruption_unknownType_returnsValidationError() throws Exception {
        mvc.perform(staffJson(post(DISRUPTIONS), Map.of("type", "UNKNOWN", "scopeType", "LINE",
                "message", MESSAGE, "lineId", UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void updateDisruption_invalidEffectivePeriod_preservesTheOriginalWindow() throws Exception {
        String start = "2030-06-01T10:00:00Z";
        String end = "2030-06-01T12:00:00Z";
        UUID id = create(Map.of("type", "DELAY", "scopeType", "PERIOD", "message", MESSAGE,
                "startTime", start, "endTime", end));
        String detail = DISRUPTIONS + "/" + id;

        mvc.perform(staffJson(patch(detail), Map.of("message", "Invalid edit", "startTime", end)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mvc.perform(get(detail)).andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(MESSAGE))
                .andExpect(jsonPath("$.startTime").value(start))
                .andExpect(jsonPath("$.endTime").value(end));

        mvc.perform(staffJson(patch(detail), Map.of("startTime", "2030-06-01T11:00:00Z")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startTime").value("2030-06-01T11:00:00Z"))
                .andExpect(jsonPath("$.endTime").value(end));
    }

    @Test
    void updateDisruption_emptyStopSelection_preservesTheExistingStops() throws Exception {
        UUID stop = jdbc.queryForObject("SELECT id FROM stops ORDER BY id LIMIT 1", UUID.class);
        UUID id = create(Map.of("type", "DIVERSION", "scopeType", "STOPS", "message", MESSAGE,
                "stopIds", List.of(stop)));
        String detail = DISRUPTIONS + "/" + id;

        mvc.perform(staffJson(patch(detail), Map.of("stopIds", List.of())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mvc.perform(get(detail)).andExpect(status().isOk())
                .andExpect(jsonPath("$.stopIds[0]").value(stop.toString()));
    }

    @Test
    void updateDisruption_reorderedStops_returnsEachNameWithItsStopId() throws Exception {
        var stops = jdbc.query("SELECT id, name FROM stops ORDER BY id LIMIT 2", (row, index) ->
                Map.entry(row.getObject("id", UUID.class), row.getString("name")));
        var first = stops.get(0);
        var second = stops.get(1);
        UUID id = create(Map.of("type", "DIVERSION", "scopeType", "STOPS", "message", MESSAGE,
                "stopIds", List.of(first.getKey(), second.getKey())));

        mvc.perform(staffJson(patch(DISRUPTIONS + "/" + id), Map.of("stopIds", List.of(second.getKey(), first.getKey()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stopIds[0]").value(second.getKey().toString()))
                .andExpect(jsonPath("$.stopNames[0]").value(second.getValue()))
                .andExpect(jsonPath("$.stopIds[1]").value(first.getKey().toString()))
                .andExpect(jsonPath("$.stopNames[1]").value(first.getValue()));
    }

    @Test
    void updateDisruption_resolutionAlreadyInProgress_rejectsEditAndKeepsResolvedState() throws Exception {
        UUID line = jdbc.queryForObject("SELECT id FROM lines ORDER BY id LIMIT 1", UUID.class);
        UUID id = create(Map.of("type", "DELAY", "scopeType", "LINE", "message", MESSAGE, "lineId", line));
        String detail = DISRUPTIONS + "/" + id;
        var edit = staffJson(patch(detail), Map.of("message", "Concurrent edit"));

        try (var executor = Executors.newSingleThreadExecutor()) {
            var pendingEdit = new TransactionTemplate(transactions).execute(transaction -> {
                disruptions.resolveDisruption(id);
                var response = executor.submit(() -> mvc.perform(edit));
                await().atMost(Duration.ofSeconds(5)).until(() -> Boolean.TRUE.equals(jdbc.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1 FROM pg_stat_activity
                            WHERE datname = current_database() AND wait_event_type = 'Lock'
                                AND query ILIKE '%disruptions%'
                        )
                        """, Boolean.class)));
                return response;
            });
            pendingEdit.get(10, TimeUnit.SECONDS).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("DISRUPTION_ALREADY_RESOLVED"));
        }

        mvc.perform(get(detail)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedAt").isNotEmpty())
                .andExpect(jsonPath("$.message").value(MESSAGE));
    }

    private UUID create(Map<String, ?> body) throws Exception {
        var response = mvc.perform(staffJson(post(DISRUPTIONS), body))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return UUID.fromString(json.readTree(response.getContentAsString()).get("id").asText());
    }

    private MockHttpServletRequestBuilder staffJson(MockHttpServletRequestBuilder request, Map<String, ?> body)
            throws Exception {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + staffToken)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
    }
}

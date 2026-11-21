package com.metroisjustabus.ticketing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.metroisjustabus.ticketing.security.CoreIdentityClient;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlGroup;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** TASK-TKP-07 / Scenario 8: exercise the real read-only HTTP API on PostgreSQL 16. */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@SqlGroup({
    @Sql(scripts = "/db/fixtures/ticket_types.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD),
    @Sql(statements = "TRUNCATE TABLE tickets, purchases, ticket_types CASCADE",
            executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
})
class TicketCatalogueIntegrationTest {

    private static final String CATALOGUE = "/api/v1/ticketing/ticket-types";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db")
            .withUsername("mjb")
            .withPassword("mjb_test_password");

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @MockBean private CoreIdentityClient core;

    @Test
    void catalogue_FourConfiguredTypes_ReturnsOrderedPricesAndConditions() throws Exception {
        mvc.perform(get(CATALOGUE))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].code").value("DAILY_24H"))
                .andExpect(jsonPath("$[0].price").value("3.00"))
                .andExpect(jsonPath("$[0].currency").value("EUR"))
                .andExpect(jsonPath("$[0].validityPolicy").value("FIRST_ACCEPTED_VALIDATION"))
                .andExpect(jsonPath("$[1].code").value("MONTHLY_PASS"))
                .andExpect(jsonPath("$[2].code").value("SINGLE_JOURNEY"))
                .andExpect(jsonPath("$[2].journeyLimit").value(1))
                .andExpect(jsonPath("$[2].validityPolicy").value("PER_JOURNEY"))
                .andExpect(jsonPath("$[3].code").value("TEN_JOURNEYS"))
                .andExpect(jsonPath("$[3].journeyLimit").value(10));
        verifyNoInteractions(core);
    }

    @Test
    void catalogue_UnavailableType_ExcludesItFromResults() throws Exception {
        jdbc.update("UPDATE ticket_types SET is_available = FALSE WHERE code = ?", "MONTHLY_PASS");
        mvc.perform(get(CATALOGUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].code").value("DAILY_24H"))
                .andExpect(jsonPath("$[1].code").value("SINGLE_JOURNEY"))
                .andExpect(jsonPath("$[2].code").value("TEN_JOURNEYS"));
    }

    @Test
    void catalogue_UpdatedConfiguredPrice_ReturnsCurrentDatabaseValue() throws Exception {
        jdbc.update("UPDATE ticket_types SET price_amount = 7.35 WHERE code = ?", "SINGLE_JOURNEY");
        mvc.perform(get(CATALOGUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[2].code").value("SINGLE_JOURNEY"))
                .andExpect(jsonPath("$[2].price").value("7.35"));
    }

    @Test
    void catalogue_NoAvailableTypes_ReturnsEmptyArray() throws Exception {
        jdbc.update("UPDATE ticket_types SET is_available = FALSE");
        mvc.perform(get(CATALOGUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void catalogue_ReadRequest_DoesNotModifyPersistedCatalogue() throws Exception {
        List<Map<String, Object>> before = snapshot();
        mvc.perform(get(CATALOGUE)).andExpect(status().isOk());
        assertEquals(before, snapshot(), "Browsing must never alter price, flags, or timestamps");
        verifyNoInteractions(core);
    }

    @Test
    void catalogue_AnonymousWriteAttempt_IsRejectedWithoutModification() throws Exception {
        List<Map<String, Object>> before = snapshot();
        mvc.perform(post(CATALOGUE)).andExpect(status().isUnauthorized());
        assertEquals(before, snapshot(), "Ticket Purchase cannot modify the staff catalogue");
        verifyNoInteractions(core);
    }

    private List<Map<String, Object>> snapshot() {
        return jdbc.queryForList("""
                SELECT id, code, name, price_amount, currency_code, journey_limit,
                       validity_policy, is_available, created_at, updated_at
                  FROM ticket_types ORDER BY code
                """);
    }
}

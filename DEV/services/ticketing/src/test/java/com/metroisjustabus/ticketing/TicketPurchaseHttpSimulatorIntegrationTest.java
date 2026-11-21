package com.metroisjustabus.ticketing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.security.CoreIdentityClient;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Real REST + Security filter + PostgreSQL + real simulator; only Core is stubbed. */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "jwt.secret=0123456789abcdef0123456789abcdef",
        "ticketing.payment.simulator.mode=APPROVE"
})
class TicketPurchaseHttpSimulatorIntegrationTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("ticketing_db").withUsername("mjb").withPassword("mjb_test_password");

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", POSTGRES::getHost);
        registry.add("DB_PORT", () -> String.valueOf(POSTGRES.getMappedPort(5432)));
        registry.add("DB_NAME", POSTGRES::getDatabaseName);
        registry.add("DB_USER", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
    }

    @Autowired MockMvc mvc;
    @Autowired TicketTypeRepository types;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;
    @MockBean CoreIdentityClient core;

    @Test
    void realSimulator_HttpPurchaseAndReplay_Return201Then200AndOneTicket() throws Exception {
        TicketType type = type();
        String authorization = bearer(UUID.randomUUID());
        String key = UUID.randomUUID().toString();
        JsonNode first = json(mvc.perform(post("/api/v1/ticketing/purchases")
                        .header("Authorization", authorization).header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(body(type.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.purchaseStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.ticketState").value("COMPRADO"))
                .andReturn());
        JsonNode replay = json(mvc.perform(post("/api/v1/ticketing/purchases")
                        .header("Authorization", authorization).header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(body(type.getId())))
                .andExpect(status().isOk()).andReturn());
        assertEquals(first.get("purchaseId"), replay.get("purchaseId"));
        assertEquals(first.get("ticketId"), replay.get("ticketId"));
        UUID purchaseId = UUID.fromString(first.get("purchaseId").asText());
        Long tickets = jdbc.queryForObject("SELECT COUNT(*) FROM tickets WHERE purchase_id=?",
                Long.class, purchaseId);
        assertNotNull(tickets);
        assertEquals(1L, tickets.longValue());
    }

    private TicketType type() {
        return types.saveAndFlush(new TicketType("TKP11_SIM_" + UUID.randomUUID().toString().substring(0, 12),
                "Test-only single journey", new BigDecimal("2.50"), "EUR", 1, "PER_JOURNEY", true));
    }

    private String bearer(UUID id) {
        Instant now = Instant.now();
        String jwt = Jwts.builder().subject(id.toString()).claim("role", "passenger").claim("ver", 0)
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.plusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
        when(core.validate(eq(jwt), isNull())).thenReturn(new CoreIdentityClient.CoreUser(id, "passenger"));
        return "Bearer " + jwt;
    }

    private static String body(UUID ticketTypeId) {
        return "{\"ticketTypeId\":\"" + ticketTypeId + "\"}";
    }

    private JsonNode json(MvcResult response) throws Exception {
        return mapper.readTree(response.getResponse().getContentAsString());
    }
}

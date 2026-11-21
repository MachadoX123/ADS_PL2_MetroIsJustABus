package com.metroisjustabus.ticketing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.purchase.payment.PaymentGateway;
import com.metroisjustabus.ticketing.purchase.payment.PaymentRequest;
import com.metroisjustabus.ticketing.purchase.payment.PaymentResult;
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
import org.springframework.http.HttpHeaders;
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

/** TASK-TKP-11: real controller/security/DB; only Core + payment boundaries are mocked. */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "jwt.secret=0123456789abcdef0123456789abcdef")
class TicketPurchaseEndpointIntegrationTest {
    private static final String SECRET = "0123456789abcdef0123456789abcdef";
    private static final String PATH = "/api/v1/ticketing/purchases";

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
    @Autowired ObjectMapper json;
    @MockBean CoreIdentityClient core;
    @MockBean PaymentGateway gateway;

    @Test
    void approved_NewPurchase_Returns201AndExactlyOnePersistedTicket() throws Exception {
        TicketType type = type(true);
        UUID passenger = UUID.randomUUID();
        String token = passengerToken(passenger);
        approve();
        MvcResult result = mvc.perform(request(type.getId(), token, UUID.randomUUID().toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.purchaseStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.ticketState").value("COMPRADO"))
                .andExpect(jsonPath("$.amount").value("3.25"))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.ticketId").isNotEmpty())
                .andExpect(content().string(not(containsString("passengerId"))))
                .andExpect(content().string(not(containsString("paymentReference"))))
                .andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        UUID purchaseId = UUID.fromString(body.get("purchaseId").asText());
        UUID ticketId = UUID.fromString(body.get("ticketId").asText());
        assertEquals(1L, count("SELECT COUNT(*) FROM purchases WHERE id=? AND passenger_id=? AND status='COMPLETED'",
                purchaseId, passenger));
        assertEquals(1L, count("SELECT COUNT(*) FROM tickets WHERE id=? AND purchase_id=? AND passenger_id=? AND state='COMPRADO'",
                ticketId, purchaseId, passenger));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void replay_CompletedPurchase_Returns200OriginalTicketAndNoSecondPayment() throws Exception {
        TicketType type = type(true);
        String token = passengerToken(UUID.randomUUID());
        String key = UUID.randomUUID().toString();
        approve();
        JsonNode first = result(mvc.perform(request(type.getId(), token, key)).andExpect(status().isCreated()).andReturn());
        JsonNode again = result(mvc.perform(request(type.getId(), token, key)).andExpect(status().isOk())
                .andExpect(jsonPath("$.purchaseStatus").value("COMPLETED")).andReturn());
        assertEquals(first.get("purchaseId"), again.get("purchaseId"));
        assertEquals(first.get("ticketId"), again.get("ticketId"));
        assertEquals(1L, count("SELECT COUNT(*) FROM tickets WHERE purchase_id=?",
                UUID.fromString(first.get("purchaseId").asText())));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void replay_ChangedTicketType_Returns409WithoutSecondPayment() throws Exception {
        TicketType first = type(true);
        TicketType second = type(true);
        String token = passengerToken(UUID.randomUUID());
        String key = UUID.randomUUID().toString();
        approve();
        mvc.perform(request(first.getId(), token, key)).andExpect(status().isCreated());
        mvc.perform(request(second.getId(), token, key)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("IDEMPOTENCY_KEY_REUSED"));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void sameKey_DifferentPassengers_AreIndependent() throws Exception {
        TicketType type = type(true);
        String key = UUID.randomUUID().toString();
        String token1 = passengerToken(UUID.randomUUID());
        String token2 = passengerToken(UUID.randomUUID());
        approve();
        JsonNode one = result(mvc.perform(request(type.getId(), token1, key)).andExpect(status().isCreated()).andReturn());
        JsonNode two = result(mvc.perform(request(type.getId(), token2, key)).andExpect(status().isCreated()).andReturn());
        assertNotEquals(one.get("purchaseId"), two.get("purchaseId"));
        verify(gateway, times(2)).authorize(any(PaymentRequest.class));
    }

    @Test
    void missingKey_Returns400AndMakesNoPayment() throws Exception {
        TicketType type = type(true);
        String token = passengerToken(UUID.randomUUID());
        mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(body(type.getId())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(gateway);
    }

    @Test
    void blankKey_Returns400AndMakesNoPayment() throws Exception {
        TicketType type = type(true);
        String token = passengerToken(UUID.randomUUID());
        mvc.perform(request(type.getId(), token, "   ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(gateway);
    }

    @Test
    void excessiveKey_Returns400AndMakesNoPayment() throws Exception {
        TicketType type = type(true);
        String token = passengerToken(UUID.randomUUID());
        mvc.perform(request(type.getId(), token, "x".repeat(256)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(gateway);
    }

    @Test
    void missingTicketType_Returns400AndMakesNoPayment() throws Exception {
        String token = passengerToken(UUID.randomUUID());
        mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.message").value(containsString("ticketTypeId")));
        verifyNoInteractions(gateway);
    }

    @Test
    void invalidTicketTypeUuid_Returns400AndMakesNoPayment() throws Exception {
        String token = passengerToken(UUID.randomUUID());
        mvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketTypeId\":\"not-uuid\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(gateway);
    }

    @Test
    void unavailableTicketType_Returns404AndMakesNoPayment() throws Exception {
        TicketType type = type(false);
        String token = passengerToken(UUID.randomUUID());
        mvc.perform(request(type.getId(), token, UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TICKET_TYPE_NOT_FOUND"));
        verifyNoInteractions(gateway);
    }

    @Test
    void nonexistentTicketType_Returns404AndMakesNoPayment() throws Exception {
        String token = passengerToken(UUID.randomUUID());
        mvc.perform(request(UUID.randomUUID(), token, UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TICKET_TYPE_NOT_FOUND"));
        verifyNoInteractions(gateway);
    }

    @Test
    void paymentRejected_Returns422AndNoTicket() throws Exception {
        TicketType type = type(true);
        UUID passenger = UUID.randomUUID();
        String token = passengerToken(passenger);
        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.rejected());
        mvc.perform(request(type.getId(), token, UUID.randomUUID().toString()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("PAYMENT_REJECTED"));
        assertEquals(0L, count("SELECT COUNT(*) FROM tickets WHERE passenger_id=?", passenger));
        assertEquals(1L, count("SELECT COUNT(*) FROM purchases WHERE passenger_id=? AND status='REJECTED'", passenger));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void paymentRejected_SameKeyReplayReturns422WithoutSecondAuthorization() throws Exception {
        TicketType type = type(true);
        UUID passenger = UUID.randomUUID();
        String token = passengerToken(passenger);
        String key = UUID.randomUUID().toString();
        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.rejected());
        mvc.perform(request(type.getId(), token, key))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("PAYMENT_REJECTED"));
        mvc.perform(request(type.getId(), token, key))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("PAYMENT_REJECTED"));
        assertEquals(0L, count("SELECT COUNT(*) FROM tickets WHERE passenger_id=?", passenger));
        assertEquals(1L, count("SELECT COUNT(*) FROM purchases WHERE passenger_id=? AND status='REJECTED'", passenger));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void paymentCompensated_ReplayDoesNotClaimSuccessfulPurchase() throws Exception {
        TicketType type = type(true);
        UUID passenger = UUID.randomUUID();
        String token = passengerToken(passenger);
        String key = UUID.randomUUID().toString();
        when(gateway.authorize(any(PaymentRequest.class)))
                .thenReturn(PaymentResult.approved("x".repeat(300)));
        when(gateway.reverse(any(UUID.class)))
                .thenReturn(com.metroisjustabus.ticketing.purchase.payment.PaymentReversalOutcome.REVERSED);
        mvc.perform(request(type.getId(), token, key))
                .andExpect(status().isInternalServerError());
        mvc.perform(request(type.getId(), token, key))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("PAYMENT_COMPENSATED"));
        assertEquals(0L, count("SELECT COUNT(*) FROM tickets WHERE passenger_id=?", passenger));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void unknownPayment_Returns202WithNoTicketAndNoSecondPaymentOnReplay() throws Exception {
        TicketType type = type(true);
        UUID passenger = UUID.randomUUID();
        String token = passengerToken(passenger);
        String key = UUID.randomUUID().toString();
        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.unknown());
        JsonNode first = result(mvc.perform(request(type.getId(), token, key))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.purchaseStatus").value("PAYMENT_UNKNOWN"))
                .andExpect(jsonPath("$.ticketId").value((Object) null)).andReturn());
        JsonNode replay = result(mvc.perform(request(type.getId(), token, key))
                .andExpect(status().isAccepted()).andReturn());
        assertEquals(first.get("purchaseId"), replay.get("purchaseId"));
        assertEquals(0L, count("SELECT COUNT(*) FROM tickets WHERE passenger_id=?", passenger));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void gatewayException_DoesNotReportSuccessAndLeavesRecoverableClaim() throws Exception {
        TicketType type = type(true);
        UUID passenger = UUID.randomUUID();
        String token = passengerToken(passenger);
        String key = UUID.randomUUID().toString();
        when(gateway.authorize(any(PaymentRequest.class))).thenThrow(new IllegalStateException("gateway private failure"));
        mvc.perform(request(type.getId(), token, key))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("gateway private failure"))));
        mvc.perform(request(type.getId(), token, key))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.ticketId").value((Object) null));
        assertEquals(1L, count("SELECT COUNT(*) FROM purchases WHERE passenger_id=?", passenger));
        assertEquals(0L, count("SELECT COUNT(*) FROM tickets WHERE passenger_id=?", passenger));
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    @Test
    void anonymousPost_Returns401BeforeGatewayOrWrites() throws Exception {
        TicketType type = type(true);
        mvc.perform(post(PATH).header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(body(type.getId())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        verifyNoInteractions(gateway);
        assertEquals(0L, count("SELECT COUNT(*) FROM purchases WHERE ticket_type_id=?", type.getId()));
    }

    @Test
    void staffPost_Returns403BeforeGatewayOrWrites() throws Exception {
        TicketType type = type(true);
        UUID staff = UUID.randomUUID();
        String token = verifiedToken(staff, "staff");
        mvc.perform(request(type.getId(), token, UUID.randomUUID().toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        verifyNoInteractions(gateway);
        assertEquals(0L, count("SELECT COUNT(*) FROM purchases WHERE ticket_type_id=?", type.getId()));
    }

    @Test
    void revokedToken_Returns401AndNoPayment() throws Exception {
        TicketType type = type(true);
        String token = token(UUID.randomUUID(), "passenger");
        when(core.validate(eq(token), isNull()))
                .thenThrow(new CoreIdentityClient.CoreInvalidTokenException());
        mvc.perform(request(type.getId(), token, UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_TOKEN"));
        verifyNoInteractions(gateway);
    }

    @Test
    void unavailableCore_Returns503AndNoPayment() throws Exception {
        TicketType type = type(true);
        String token = token(UUID.randomUUID(), "passenger");
        when(core.validate(eq(token), isNull()))
                .thenThrow(new CoreIdentityClient.CoreUnavailableException());
        mvc.perform(request(type.getId(), token, UUID.randomUUID().toString()))
                .andExpect(status().isServiceUnavailable());
        verifyNoInteractions(gateway);
    }

    @Test
    void correlationHeader_ReachesCoreForAuthenticatedPurchase() throws Exception {
        TicketType type = type(true);
        UUID passenger = UUID.randomUUID();
        String token = token(passenger, "passenger");
        when(core.validate(eq(token), eq("tkp11-correlation")))
                .thenReturn(new CoreIdentityClient.CoreUser(passenger, "passenger"));
        approve();
        mvc.perform(request(type.getId(), token, UUID.randomUUID().toString())
                        .header("X-Correlation-ID", "tkp11-correlation"))
                .andExpect(status().isCreated());
        verify(core).validate(token, "tkp11-correlation");
        verify(gateway, times(1)).authorize(any(PaymentRequest.class));
    }

    private TicketType type(boolean available) {
        return types.saveAndFlush(new TicketType("TKP11_" + UUID.randomUUID().toString().substring(0, 12),
                "Test-only fare", new BigDecimal("3.25"), "EUR", 1, "PER_JOURNEY", available));
    }

    private static String body(UUID typeId) {
        return "{\"ticketTypeId\":\"" + typeId + "\"}";
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request(
            UUID typeId, String token, String key) {
        return post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
                .content(body(typeId));
    }

    private String passengerToken(UUID id) {
        return verifiedToken(id, "passenger");
    }

    private String verifiedToken(UUID id, String role) {
        String signed = token(id, role);
        when(core.validate(eq(signed), isNull())).thenReturn(new CoreIdentityClient.CoreUser(id, role));
        return signed;
    }

    private static String token(UUID id, String role) {
        Instant now = Instant.now();
        return Jwts.builder().subject(id.toString()).claim("role", role).claim("ver", 0)
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.plusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private void approve() {
        when(gateway.authorize(any(PaymentRequest.class))).thenAnswer(call -> {
            PaymentRequest payment = call.getArgument(0);
            return PaymentResult.approved("SIM-" + payment.operationId());
        });
    }

    private JsonNode result(MvcResult mvcResult) throws Exception {
        return json.readTree(mvcResult.getResponse().getContentAsString());
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        assertNotNull(value);
        return value;
    }
}

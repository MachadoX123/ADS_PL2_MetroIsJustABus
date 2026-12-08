package com.metroisjustabus.ticketing;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import com.metroisjustabus.ticketing.purchase.PurchaseRecoveryService;
import com.metroisjustabus.ticketing.purchase.PurchaseRepository;
import com.metroisjustabus.ticketing.purchase.payment.PaymentGateway;
import com.metroisjustabus.ticketing.purchase.payment.PaymentRequest;
import com.metroisjustabus.ticketing.purchase.payment.PaymentResult;
import com.metroisjustabus.ticketing.purchase.payment.PaymentState;
import com.metroisjustabus.ticketing.purchase.payment.PaymentStatus;
import com.metroisjustabus.ticketing.security.CoreIdentityClient;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Sql(scripts = "/db/fixtures/ticket_types.sql")
@TestPropertySource(properties = "jwt.secret=0123456789abcdef0123456789abcdef")
class StaffTicketCatalogueIntegrationTest {
    private static final String SECRET = "0123456789abcdef0123456789abcdef";
    private static final String PUBLIC = "/api/v1/ticketing/ticket-types";
    private static final String STAFF = "/api/v1/ticketing/staff/ticket-types";
    private static final String CHECKOUT = "/api/v1/ticketing/purchases/checkout";
    private static final UUID SINGLE = UUID.fromString("00000000-0000-4000-8000-000000000101");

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
    @Autowired ObjectMapper json;
    @Autowired TicketTypeRepository types;
    @Autowired PurchaseRepository purchases;
    @Autowired TicketRepository tickets;
    @Autowired PurchaseRecoveryService recovery;
    @MockBean CoreIdentityClient core;
    @MockBean PaymentGateway gateway;

    @Test
    void updateType_staffEditsAndRestoresAvailability_refetchShowsSavedType() throws Exception {
        String staff = token("staff");
        mvc.perform(get(STAFF).header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].code").value("DAILY_24H"));
        edit(staff, SINGLE, """
                {"name":" Express journey ", "price":"1.75", "available":false}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(SINGLE.toString()))
                .andExpect(jsonPath("$.code").value("SINGLE_JOURNEY"))
                .andExpect(jsonPath("$.name").value("Express journey"))
                .andExpect(jsonPath("$.price").value("1.75"))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.journeyLimit").value(1))
                .andExpect(jsonPath("$.validityPolicy").value("PER_JOURNEY"))
                .andExpect(jsonPath("$.available").value(false));
        mvc.perform(get(STAFF).header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[2].code").value("SINGLE_JOURNEY"))
                .andExpect(jsonPath("$[2].available").value(false));
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)));

        edit(staff, SINGLE, "{\"available\":true}").andExpect(status().isOk());
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[2].code").value("SINGLE_JOURNEY"))
                .andExpect(jsonPath("$[2].name").value("Express journey"))
                .andExpect(jsonPath("$[2].price").value("1.75"));
    }

    @Test
    void catalogue_guestAndPassengerReceiveUnauthorizedAndForbidden_publicReadsSucceed() throws Exception {
        String passenger = token("passenger");
        mvc.perform(get(STAFF)).andExpect(status().isUnauthorized());
        mvc.perform(get(STAFF).header(HttpHeaders.AUTHORIZATION, passenger)).andExpect(status().isForbidden());
        mvc.perform(editRequest(SINGLE, "{\"price\":\"1.75\"}")).andExpect(status().isUnauthorized());
        edit(passenger, SINGLE, "{\"price\":\"1.75\"}").andExpect(status().isForbidden());
        mvc.perform(get(PUBLIC)).andExpect(status().isOk())
                .andExpect(jsonPath("$[2].price").value("1.00"));
    }

    @Test
    void updateType_invalidFields_preserveOriginalEntry() throws Exception {
        String staff = token("staff");
        for (String body : List.of(
                "{\"price\":\"-1.00\",\"available\":false}",
                "{\"price\":\"0.00\"}", "{\"price\":\"1.001\"}",
                "{\"price\":\"100000000.00\"}", "{\"name\":\"   \"}",
                "{\"name\":\"" + "a".repeat(256) + "\"}",
                "{\"price\":null}", "{\"available\":null}", "{\"name\":null}",
                "{\"available\":\"false\"}", "{\"name\":5}", "{\"currency\":\"GBP\"}", "{}")) {
            edit(staff, SINGLE, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        mvc.perform(get(PUBLIC)).andExpect(status().isOk())
                .andExpect(jsonPath("$[2].price").value("1.00"))
                .andExpect(jsonPath("$[2].name").value("Fixture: single journey"));
    }

    @Test
    void catalogue_unknownAndLegacyTypes_excludesThemFromStaffManagement() throws Exception {
        String staff = token("staff");
        TicketType legacy = types.saveAndFlush(new TicketType("DEMO_SINGLE_1",
                "Legacy demo", new BigDecimal("2.50"), "EUR", 1, "PER_JOURNEY", true));
        mvc.perform(get(STAFF).header(HttpHeaders.AUTHORIZATION, staff))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(4)));
        edit(staff, legacy.getId(), "{\"available\":false}").andExpect(status().isNotFound());
        edit(staff, UUID.randomUUID(), "{\"available\":false}").andExpect(status().isNotFound());
        mvc.perform(get(PUBLIC)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void updateType_concurrentEditsOfDistinctFields_preservesBothChanges() throws Exception {
        String firstStaff = token("staff");
        String secondStaff = token("staff");
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var name = pool.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return edit(firstStaff, SINGLE, "{\"name\":\"New name\"}");
            });
            var price = pool.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return edit(secondStaff, SINGLE, "{\"price\":\"2.25\"}");
            });
            start.countDown();
            name.get(10, TimeUnit.SECONDS).andExpect(status().isOk());
            price.get(10, TimeUnit.SECONDS).andExpect(status().isOk());
        }
        TicketType saved = types.findById(SINGLE).orElseThrow();
        assertEquals("New name", saved.getName());
        assertEquals(new BigDecimal("2.25"), saved.getPriceAmount());
    }

    @Test
    void purchase_staffChangesFareAndAvailability_preservesClaimAndUsesNewFareAfterReactivation() throws Exception {
        String staff = token("staff");
        String passenger = token("passenger");
        String key = UUID.randomUUID().toString();
        when(gateway.authorize(any(PaymentRequest.class)))
                .thenReturn(PaymentResult.unknown(), PaymentResult.approved("NEW-FARE"));

        var first = purchase(passenger, key).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.amount").value("1.00")).andReturn();
        UUID purchaseId = UUID.fromString(json.readTree(first.getResponse().getContentAsString())
                .get("purchaseId").asText());
        UUID paymentId = purchases.findById(purchaseId).orElseThrow().getPaymentOperationId();

        edit(staff, SINGLE, "{\"price\":\"1.75\",\"available\":false}").andExpect(status().isOk());
        purchase(passenger, UUID.randomUUID().toString()).andExpect(status().isNotFound());
        purchase(passenger, key).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.purchaseId").value(purchaseId.toString()))
                .andExpect(jsonPath("$.amount").value("1.00"));
        when(gateway.lookup(paymentId)).thenReturn(new PaymentStatus(PaymentState.APPROVED, "OLD-FARE"));
        assertTrue(recovery.reconcile(purchaseId));
        UUID ticketId = tickets.findByPurchase_Id(purchaseId).orElseThrow().getId();
        purchase(passenger, key).andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketId").value(ticketId.toString()))
                .andExpect(jsonPath("$.amount").value("1.00"));
        assertEquals(1, tickets.count());

        edit(staff, SINGLE, "{\"available\":true}").andExpect(status().isOk());
        purchase(passenger, UUID.randomUUID().toString()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("1.75"));
        var payments = ArgumentCaptor.forClass(PaymentRequest.class);
        verify(gateway, times(2)).authorize(payments.capture());
        assertEquals(new BigDecimal("1.00"), payments.getAllValues().getFirst().amount());
        assertEquals(new BigDecimal("1.75"), payments.getAllValues().getLast().amount());
        assertEquals(2, tickets.count());
    }

    @Test
    void checkout_requestLostBeforeClaim_requiresCurrentFareBeforeCharging() throws Exception {
        String passenger = token("passenger");
        String key = UUID.randomUUID().toString();
        // The first browser request never reached Ticketing, so only the browser has the key.
        edit(token("staff"), SINGLE, "{\"price\":\"2.00\"}").andExpect(status().isOk());

        checkout(passenger, key, "\"mode\":\"REPLAY\"").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("PURCHASE_NOT_FOUND"));
        checkout(passenger, key, confirmFare("1.00", "EUR")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("FARE_CHANGED"));
        checkout(passenger, key, confirmFare("2.00", "USD")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("FARE_CHANGED"));
        assertEquals(0, purchases.count());
        assertEquals(0, tickets.count());
        verifyNoInteractions(gateway);

        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.approved("CONFIRMED-FARE"));
        checkout(passenger, key, confirmFare("2.0", "EUR")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("2.00"));
        checkout(passenger, key, "\"mode\":\"REPLAY\"").andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value("2.00"));
        checkout(token("passenger"), key, "\"mode\":\"REPLAY\"").andExpect(status().isNotFound());
        var payment = ArgumentCaptor.forClass(PaymentRequest.class);
        verify(gateway).authorize(payment.capture());
        assertEquals(new BigDecimal("2.00"), payment.getValue().amount());
        assertEquals(1, tickets.count());
    }

    @Test
    void checkout_catalogueChangesAfterClaim_usesRecordedFare() throws Exception {
        String passenger = token("passenger");
        String key = UUID.randomUUID().toString();
        when(gateway.authorize(any(PaymentRequest.class))).thenReturn(PaymentResult.unknown());
        var first = checkout(passenger, key, confirmFare("1.00", "EUR")).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.amount").value("1.00")).andReturn();
        String purchaseId = json.readTree(first.getResponse().getContentAsString()).get("purchaseId").asText();

        edit(token("staff"), SINGLE, "{\"price\":\"2.00\",\"available\":false}").andExpect(status().isOk());
        checkout(passenger, key, "\"mode\":\"REPLAY\"").andExpect(status().isAccepted())
                .andExpect(jsonPath("$.purchaseId").value(purchaseId))
                .andExpect(jsonPath("$.amount").value("1.00"));
        checkout(passenger, key, confirmFare("2.00", "EUR")).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.purchaseId").value(purchaseId))
                .andExpect(jsonPath("$.amount").value("1.00"));
        verify(gateway).authorize(any(PaymentRequest.class));
        assertEquals(1, purchases.count());
    }

    @Test
    void checkout_invalidModeOrFare_rejectsBeforeCreatingPurchase() throws Exception {
        String passenger = token("passenger");
        String key = UUID.randomUUID().toString();
        for (String request : List.of("\"mode\":\"CONFIRM\"", "\"mode\":\"OTHER\"",
                "\"mode\":\"REPLAY\",\"expectedFare\":{\"amount\":\"1.00\",\"currency\":\"EUR\"}",
                confirmFare("1.001", "EUR"), confirmFare("1.00", "INVALID"))) {
            checkout(passenger, key, request).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        }
        checkout(token("staff"), key, confirmFare("1.00", "EUR")).andExpect(status().isForbidden());
        assertEquals(0, purchases.count());
        verifyNoInteractions(gateway);
    }

    private String token(String role) {
        UUID id = UUID.randomUUID();
        String jwt = Jwts.builder().subject(id.toString()).claim("role", role)
                .claim("ver", 0).issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(120)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
        when(core.validate(eq(jwt), isNull()))
                .thenReturn(new CoreIdentityClient.CoreUser(id, role));
        return "Bearer " + jwt;
    }

    private static MockHttpServletRequestBuilder editRequest(UUID id, String body) {
        return patch(STAFF + "/" + id).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions edit(String auth, UUID id, String body) throws Exception {
        return mvc.perform(editRequest(id, body).header(HttpHeaders.AUTHORIZATION, auth));
    }

    private ResultActions purchase(String auth, String key) throws Exception {
        return mvc.perform(post("/api/v1/ticketing/purchases").header(HttpHeaders.AUTHORIZATION, auth)
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticketTypeId\":\"" + SINGLE + "\"}"));
    }

    private ResultActions checkout(String auth, String key, String checkoutFields) throws Exception {
        return mvc.perform(post(CHECKOUT).header(HttpHeaders.AUTHORIZATION, auth)
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
                .content("{\"ticketTypeId\":\"" + SINGLE + "\"," + checkoutFields + "}"));
    }

    private static String confirmFare(String amount, String currency) {
        return "\"mode\":\"CONFIRM\",\"expectedFare\":{\"amount\":\"%s\",\"currency\":\"%s\"}"
                .formatted(amount, currency);
    }
}

package com.metroisjustabus.ticketing;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.api.TicketingExceptionHandler;
import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.api.dto.TicketTypeResponse;
import com.metroisjustabus.ticketing.purchase.api.IdempotencyKeyValidator;
import com.metroisjustabus.ticketing.purchase.api.dto.CreatePurchaseRequest;
import com.metroisjustabus.ticketing.purchase.api.dto.PurchaseResponse;
import com.metroisjustabus.ticketing.ticket.api.dto.TicketSummaryResponse;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * TASK-TKP-06 contract-focused MVC tests. The nested controller is TEST-ONLY.
 * These tests do not imply that production purchase/payment endpoints exist yet.
 * Security and real PostgreSQL are independently tested in TASK-TKP-03/04/05.
 */
class TicketingApiContractTest {

    private static final String PURCHASE_PROBE = "/__tkp06/purchases";
    private static final String TYPE_ID = "00000000-0000-4000-8000-000000000103";
    private static final LocalValidatorFactoryBean VALIDATOR = new LocalValidatorFactoryBean();
    private static MockMvc mvc;

    @BeforeAll
    static void createMvc() {
        VALIDATOR.afterPropertiesSet();
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        mvc = MockMvcBuilders.standaloneSetup(new ContractProbeController())
                .setControllerAdvice(new TicketingExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .setValidator(VALIDATOR)
                .build();
    }

    @AfterAll
    static void closeValidator() {
        VALIDATOR.destroy();
    }

    @Test
    void purchase_ValidBodyAndHeader_UsesProvisionalDtoResponse() throws Exception {
        mvc.perform(post(PURCHASE_PROBE)
                        .header("Idempotency-Key", "request-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketTypeId\":\"" + TYPE_ID + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.purchaseStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.ticketState").value("COMPRADO"))
                .andExpect(jsonPath("$.amount").value("3.00"))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.ticketId").isNotEmpty())
                .andExpect(jsonPath("$.purchaseId").isNotEmpty())
                .andExpect(content().string(not(containsString("passengerId"))));
    }

    @Test
    void purchase_MissingTicketTypeId_Returns400ErrorEnvelope() throws Exception {
        mvc.perform(post(PURCHASE_PROBE).header("Idempotency-Key", "request-123")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value(containsString("ticketTypeId")));
    }

    @Test
    void purchase_InvalidTicketTypeUuid_Returns400ErrorEnvelope() throws Exception {
        mvc.perform(post(PURCHASE_PROBE).header("Idempotency-Key", "request-123")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ticketTypeId\":\"invalid\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void purchase_MalformedJson_Returns400ErrorEnvelope() throws Exception {
        mvc.perform(post(PURCHASE_PROBE).header("Idempotency-Key", "request-123")
                        .contentType(MediaType.APPLICATION_JSON).content("{not json}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void purchase_MissingIdempotencyKey_Returns400ErrorEnvelope() throws Exception {
        mvc.perform(post(PURCHASE_PROBE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketTypeId\":\"" + TYPE_ID + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.message").value(containsString("Idempotency-Key")));
    }

    @Test
    void purchase_BlankIdempotencyKey_Returns400ErrorEnvelope() throws Exception {
        mvc.perform(post(PURCHASE_PROBE).header("Idempotency-Key", "   ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketTypeId\":\"" + TYPE_ID + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void purchase_OverlongIdempotencyKey_Returns400ErrorEnvelope() throws Exception {
        mvc.perform(post(PURCHASE_PROBE).header("Idempotency-Key", "a".repeat(256))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ticketTypeId\":\"" + TYPE_ID + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void catalogue_ConfiguredType_SerializesPriceAndValidityPolicyWithoutEntityFields() throws Exception {
        mvc.perform(get("/__tkp06/ticket-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("DAILY_24H"))
                .andExpect(jsonPath("$[0].price").value("3.00"))
                .andExpect(jsonPath("$[0].validityPolicy").value("FIRST_ACCEPTED_VALIDATION"))
                .andExpect(content().string(not(containsString("priceAmount"))))
                .andExpect(content().string(not(containsString("createdAt"))));
    }

    @Test
    void tickets_UnvalidatedPass_SerializesNullableValidityWithoutOwner() throws Exception {
        mvc.perform(get("/__tkp06/tickets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticketTypeId").value(TYPE_ID))
                .andExpect(jsonPath("$[0].state").value("COMPRADO"))
                .andExpect(jsonPath("$[0].remainingJourneys").value((Object) null))
                .andExpect(jsonPath("$[0].firstValidatedAt").value((Object) null))
                .andExpect(jsonPath("$[0].expiresAt").value((Object) null))
                .andExpect(content().string(not(containsString("passengerId"))))
                .andExpect(content().string(not(containsString("paymentOperationId"))));
    }

    @Test
    void purchaseRequest_DeclaredFields_ExcludePassengerIdAndPaymentData() {
        var components = CreatePurchaseRequest.class.getRecordComponents();
        assertEquals(1, components.length);
        assertEquals("ticketTypeId", components[0].getName());
        assertFalse(List.of(components).stream().anyMatch(component ->
                component.getName().equals("passengerId") || component.getName().equals("amount")));
    }

    @Test
    void error_NotFoundException_Returns404Envelope() throws Exception {
        mvc.perform(get("/__tkp06/errors/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TICKET_TYPE_NOT_FOUND"));
    }

    @Test
    void error_ConflictException_Returns409Envelope() throws Exception {
        mvc.perform(get("/__tkp06/errors/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"));
    }

    @Test
    void error_BusinessRuleException_Returns422Envelope() throws Exception {
        mvc.perform(get("/__tkp06/errors/business-rule"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("BUSINESS_RULE_VIOLATION"));
    }

    @Test
    void error_DatabaseConflict_DoesNotExposeSqlDetails() throws Exception {
        mvc.perform(get("/__tkp06/errors/database"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONFLICT"))
                .andExpect(content().string(not(containsString("uq_purchases_passenger_key"))));
    }

    @Test
    void error_UnexpectedRuntimeException_UsesSafe500Envelope() throws Exception {
        mvc.perform(get("/__tkp06/errors/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("private internal details"))));
    }

    /** Test-only MVC contract probe; not discovered as a production application controller. */
    @RestController
    @Profile("tkp06-contract-probe-only")
    static class ContractProbeController {

        @PostMapping(PURCHASE_PROBE)
        ResponseEntity<PurchaseResponse> purchase(@Valid @RequestBody CreatePurchaseRequest request,
                @RequestHeader("Idempotency-Key") String idempotencyKey) {
            IdempotencyKeyValidator.requireValid(idempotencyKey);
            return ResponseEntity.status(HttpStatus.CREATED).body(new PurchaseResponse(
                    UUID.randomUUID(), "COMPLETED", UUID.randomUUID(), "COMPRADO", "3.00", "EUR"));
        }

        @GetMapping("/__tkp06/ticket-types")
        List<TicketTypeResponse> catalogue() {
            var type = new TicketType("DAILY_24H", "Fixture daily", new BigDecimal("3.00"),
                    "EUR", null, "FIRST_ACCEPTED_VALIDATION", true);
            return List.of(TicketTypeResponse.from(type));
        }

        @GetMapping("/__tkp06/tickets")
        List<TicketSummaryResponse> tickets() {
            return List.of(new TicketSummaryResponse(UUID.randomUUID(), UUID.fromString(TYPE_ID),
                    "Fixture daily", "COMPRADO", null, null, null));
        }

        @GetMapping("/__tkp06/errors/not-found")
        void notFound() { throw TicketingApiException.notFound("TICKET_TYPE_NOT_FOUND", "Ticket type not found"); }

        @GetMapping("/__tkp06/errors/conflict")
        void conflict() { throw TicketingApiException.conflict("CONFLICT", "Operation conflicts with existing data"); }

        @GetMapping("/__tkp06/errors/business-rule")
        void businessRule() { throw TicketingApiException.businessRule("BUSINESS_RULE_VIOLATION", "Purchase not permitted"); }

        @GetMapping("/__tkp06/errors/database")
        void database() { throw new DataIntegrityViolationException("uq_purchases_passenger_key: private SQL detail"); }

        @GetMapping("/__tkp06/errors/unexpected")
        void unexpected() { throw new IllegalStateException("private internal details"); }
    }
}

package com.metroisjustabus.ticketing.purchase.api;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.catalogue.TicketTypeUnavailableException;
import com.metroisjustabus.ticketing.purchase.IdempotencyPayloadMismatchException;
import com.metroisjustabus.ticketing.purchase.Purchase;
import com.metroisjustabus.ticketing.purchase.PurchaseFare;
import com.metroisjustabus.ticketing.purchase.PurchaseFareChangedException;
import com.metroisjustabus.ticketing.purchase.PurchaseNotFoundException;
import com.metroisjustabus.ticketing.purchase.PurchaseProcessingResult;
import com.metroisjustabus.ticketing.purchase.PurchaseRepository;
import com.metroisjustabus.ticketing.purchase.PurchaseRecoveryService;
import com.metroisjustabus.ticketing.purchase.PurchaseWorkflowService;
import com.metroisjustabus.ticketing.purchase.api.dto.CheckoutPurchaseRequest;
import com.metroisjustabus.ticketing.purchase.api.dto.CreatePurchaseRequest;
import com.metroisjustabus.ticketing.purchase.api.dto.PurchaseResponse;
import com.metroisjustabus.ticketing.purchase.payment.PaymentOutcome;
import com.metroisjustabus.ticketing.security.TicketingPrincipal;
import jakarta.validation.Valid;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * TASK-TKP-11: Ticketing purchase HTTP boundary.
 * Identity is derived only from the Core-verified security principal, never JSON.
 * Provisional HTTP replay/pending statuses must be reviewed under DEC-TKP-04.
 */
@RestController
@RequestMapping("/api/v1/ticketing/purchases")
public class PurchaseController {

    private final PurchaseWorkflowService workflow;
    private final PurchaseRepository purchases;

    public PurchaseController(PurchaseWorkflowService workflow, PurchaseRepository purchases) {
        this.workflow = workflow;
        this.purchases = purchases;
    }

    @PostMapping
    public ResponseEntity<PurchaseResponse> purchase(
            @AuthenticationPrincipal TicketingPrincipal passenger,
            @Valid @RequestBody CreatePurchaseRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        String key = IdempotencyKeyValidator.requireValid(idempotencyKey);
        UUID passengerId = verifiedPassengerId(passenger);
        return respond(passengerId, () -> workflow.purchase(passengerId, request.ticketTypeId(), key));
    }

    @PostMapping("/checkout")
    public ResponseEntity<PurchaseResponse> checkout(
            @AuthenticationPrincipal TicketingPrincipal passenger,
            @Valid @RequestBody CheckoutPurchaseRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        String key = IdempotencyKeyValidator.requireValid(idempotencyKey);
        UUID passengerId = verifiedPassengerId(passenger);
        return respond(passengerId, () -> switch (request.mode()) {
            case REPLAY -> workflow.replay(passengerId, request.ticketTypeId(), key);
            case CONFIRM -> workflow.purchase(passengerId, request.ticketTypeId(), key,
                    new PurchaseFare(request.expectedFare().amount(), request.expectedFare().currency()));
        });
    }

    private static UUID verifiedPassengerId(TicketingPrincipal passenger) {
        // SecurityFilterChain denies unauthenticated and non-passenger requests
        // before entering this method. Also fail closed if principal wiring breaks.
        if (passenger == null || !"passenger".equals(passenger.role())) {
            throw new IllegalStateException("Verified passenger identity is required");
        }
        return passenger.userId();
    }

    private ResponseEntity<PurchaseResponse> respond(UUID passengerId, Supplier<PurchaseProcessingResult> action) {
        PurchaseProcessingResult result;
        try {
            result = action.get();
        } catch (IdempotencyPayloadMismatchException e) {
            throw TicketingApiException.conflict("IDEMPOTENCY_KEY_REUSED",
                    "Idempotency-Key was already used with another purchase request");
        } catch (TicketTypeUnavailableException e) {
            throw TicketingApiException.notFound("TICKET_TYPE_NOT_FOUND",
                    "Ticket type does not exist or is unavailable");
        } catch (PurchaseNotFoundException e) {
            throw TicketingApiException.notFound("PURCHASE_NOT_FOUND", e.getMessage());
        } catch (PurchaseFareChangedException e) {
            throw TicketingApiException.conflict("FARE_CHANGED", e.getMessage());
        }

        // Confirmed refusals remain errors on every replay, not 202 success.
        if (result.immediatePaymentOutcome() == PaymentOutcome.REJECTED
                || PurchaseRecoveryService.REJECTED.equals(result.purchaseStatus())) {
            throw TicketingApiException.businessRule("PAYMENT_REJECTED", "Payment was rejected");
        }

        if (PurchaseRecoveryService.COMPENSATED.equals(result.purchaseStatus())) {
            throw TicketingApiException.businessRule("PAYMENT_COMPENSATED",
                    "Payment was reversed; no ticket was issued");
        }

        Purchase persisted = purchases.findByIdAndPassengerId(result.purchaseId(), passengerId)
                .orElseThrow(() -> new IllegalStateException("Purchase result was not persisted"));
        PurchaseResponse body = new PurchaseResponse(
                result.purchaseId(), result.purchaseStatus(), result.ticketId(),
                result.ticketState() == null ? null : result.ticketState().name(),
                persisted.getAmountSnapshot().toPlainString(), persisted.getCurrencySnapshot());

        HttpStatus status = result.completed()
                ? (result.newlyClaimed() ? HttpStatus.CREATED : HttpStatus.OK)
                : HttpStatus.ACCEPTED;
        // In particular, a pending replay MUST NOT return 201 or claim ticket issuance.
        return ResponseEntity.status(status).header("Cache-Control", "no-store").body(body);
    }
}

package com.metroisjustabus.ticketing.purchase;

import com.metroisjustabus.ticketing.catalogue.TicketType;
import com.metroisjustabus.ticketing.catalogue.TicketTypeUnavailableException;
import com.metroisjustabus.ticketing.catalogue.TicketTypeRepository;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * TASK-TKP-09: durable, atomic "first writer wins" purchase-operation claim.
 *
 * PostgreSQL UNIQUE(passenger_id, idempotency_key) is the concurrency arbiter.
 * INSERT ... ON CONFLICT DO NOTHING avoids a failed/aborted transaction on a
 * concurrent duplicate. The following SELECT observes the winner under
 * PostgreSQL READ COMMITTED, including after a concurrent INSERT commits.
 *
 * Each claim finishes its own short REQUIRES_NEW transaction; no call to
 * PaymentGateway is made while database locks/transactions are held.
 * A replay is NEVER eligible for a second authorization. A crash after the
 * claim leaves PENDING_PAYMENT for explicit reconciliation (TASK-TKP-12),
 * not a lease that would allow a second blind payment attempt.
 */
@Service
public class PurchaseOperationService {

    public static final String INITIAL_STATUS = "PENDING_PAYMENT";

    private static final String INSERT_CLAIM = """
            INSERT INTO purchases (
                id, passenger_id, ticket_type_id, idempotency_key,
                request_fingerprint, status, amount_snapshot, currency_snapshot,
                payment_operation_id
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (passenger_id, idempotency_key) DO NOTHING
            """;

    private final PurchaseRepository purchases;
    private final TicketTypeRepository ticketTypes;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate claimTransaction;

    public PurchaseOperationService(PurchaseRepository purchases,
                                    TicketTypeRepository ticketTypes,
                                    JdbcTemplate jdbc,
                                    PlatformTransactionManager transactionManager) {
        this.purchases = purchases;
        this.ticketTypes = ticketTypes;
        this.jdbc = jdbc;
        this.claimTransaction = new TransactionTemplate(transactionManager);
        this.claimTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.claimTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /**
     * Called with the verified Core passenger UUID from the future controller.
     * The idempotency header is opaque: it is deliberately NOT trimmed.
     */
    public PurchaseClaimResult claim(UUID verifiedPassengerId, UUID ticketTypeId,
                                     String idempotencyKey) {
        Objects.requireNonNull(verifiedPassengerId, "verifiedPassengerId is required");
        Objects.requireNonNull(ticketTypeId, "ticketTypeId is required");
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 255) {
            throw new IllegalArgumentException(
                    "Idempotency-Key must be non-blank and at most 255 characters");
        }

        String fingerprint = PurchaseRequestFingerprint.forTicketType(ticketTypeId);
        return Objects.requireNonNull(claimTransaction.execute(status -> {
            // Existing successful/pending/failed operations always take priority
            // over current catalogue availability and price changes.
            var existing = purchases.findByPassengerIdAndIdempotencyKey(
                    verifiedPassengerId, idempotencyKey);
            if (existing.isPresent()) {
                return replay(existing.orElseThrow(), fingerprint);
            }

            TicketType type = ticketTypes.findById(ticketTypeId)
                    .filter(TicketType::isAvailable)
                    .orElseThrow(() -> new TicketTypeUnavailableException());

            UUID newPurchaseId = UUID.randomUUID();
            UUID newPaymentOperationId = UUID.randomUUID();
            int inserted = jdbc.update(INSERT_CLAIM,
                    newPurchaseId, verifiedPassengerId, ticketTypeId, idempotencyKey,
                    fingerprint, INITIAL_STATUS, type.getPriceAmount(),
                    type.getCurrencyCode(), newPaymentOperationId);

            // Another transaction may have inserted the same key while we
            // were checking availability. Its committed row is authoritative.
            Purchase durable = purchases.findByPassengerIdAndIdempotencyKey(
                    verifiedPassengerId, idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException("Purchase claim was not persisted"));
            if (inserted == 0) {
                return replay(durable, fingerprint);
            }
            return snapshot(durable, true);
        }));
    }

    private PurchaseClaimResult replay(Purchase purchase, String requestedFingerprint) {
        if (!purchase.getRequestFingerprint().equals(requestedFingerprint)) {
            throw new IdempotencyPayloadMismatchException();
        }
        return snapshot(purchase, false);
    }

    private PurchaseClaimResult snapshot(Purchase purchase, boolean newlyClaimed) {
        return new PurchaseClaimResult(
                purchase.getId(), purchase.getPassengerId(), purchase.getTicketType().getId(),
                purchase.getPaymentOperationId(), purchase.getRequestFingerprint(),
                purchase.getStatus(), purchase.getAmountSnapshot(),
                purchase.getCurrencySnapshot(), newlyClaimed);
    }
}

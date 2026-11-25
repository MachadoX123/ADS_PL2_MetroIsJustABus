package com.metroisjustabus.ticketing.purchase;

import com.metroisjustabus.ticketing.purchase.payment.PaymentGateway;
import com.metroisjustabus.ticketing.purchase.payment.PaymentReversalOutcome;
import com.metroisjustabus.ticketing.purchase.payment.PaymentState;
import com.metroisjustabus.ticketing.purchase.payment.PaymentStatus;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * TASK-TKP-12: a small, durable Saga/reconciliation coordinator.
 *
 * The database records every definitive payment outcome, and a short recovery
 * lease bounds concurrent worker attempts. The gateway is NEVER called inside
 * a database transaction; lookup is read-only and NEVER re-authorizes.
 *
 * Background polling is opt-in until the provisional in-memory simulator is
 * accepted by the team. A missing provider operation is NOT proof of rejection
 * (the simulator loses its memory on restart), so it stays recoverable.
 */
@Service
public class PurchaseRecoveryService {
    private static final Logger log = LoggerFactory.getLogger(PurchaseRecoveryService.class);

    public static final String PAYMENT_UNKNOWN = "PAYMENT_UNKNOWN";
    public static final String PAYMENT_APPROVED = "PAYMENT_APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String COMPENSATING = "COMPENSATING";
    public static final String COMPENSATION_PENDING = "COMPENSATION_PENDING";
    public static final String COMPENSATED = "COMPENSATED";

    private final PurchaseRepository purchases;
    private final TicketRepository tickets;
    private final PurchaseIssuanceService issuance;
    private final PaymentGateway gateway;
    private final TransactionTemplate transaction;
    private final int maxAttempts;
    private final long leaseSeconds;

    public PurchaseRecoveryService(PurchaseRepository purchases,
                                   TicketRepository tickets,
                                   PurchaseIssuanceService issuance,
                                   PaymentGateway gateway,
                                   PlatformTransactionManager transactionManager,
                                   @Value("${ticketing.purchase.recovery.max-attempts:3}") int maxAttempts,
                                   @Value("${ticketing.purchase.recovery.lease-seconds:120}") long leaseSeconds) {
        this.purchases = purchases;
        this.tickets = tickets;
        this.issuance = issuance;
        this.gateway = gateway;
        this.maxAttempts = maxAttempts;
        this.leaseSeconds = leaseSeconds;
        if (maxAttempts < 1 || maxAttempts > 20 || leaseSeconds < 30 || leaseSeconds > 3600) {
            throw new IllegalArgumentException("Invalid purchase recovery bounds");
        }
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** Persist confirmed refusal. This is terminal and must replay as refusal. */
    public void recordRejected(UUID purchaseId) {
        change(purchaseId, purchase -> {
            if (REJECTED.equals(purchase.getStatus())) return;
            requireStatus(purchase, PurchaseOperationService.INITIAL_STATUS, PAYMENT_UNKNOWN);
            purchase.recordStatus(REJECTED, null, "PAYMENT_REJECTED");
        });
    }

    /** A timeout or communication exception is NOT a rejection or approval. */
    public void recordUnknown(UUID purchaseId, String errorCode) {
        change(purchaseId, purchase -> {
            if (PurchaseOperationService.INITIAL_STATUS.equals(purchase.getStatus())
                    || PAYMENT_UNKNOWN.equals(purchase.getStatus())) {
                purchase.recordStatus(PAYMENT_UNKNOWN, null, errorCode);
            }
        });
    }

    /** Persist proven approval before the ticket transaction. */
    public void recordApproved(UUID purchaseId, String paymentReference) {
        if (paymentReference == null || paymentReference.isBlank() || paymentReference.length() > 255) {
            throw new IllegalArgumentException("Confirmed payment reference must fit the database column");
        }
        change(purchaseId, purchase -> {
            if (PurchaseIssuanceService.COMPLETED_STATUS.equals(purchase.getStatus())) return;
            requireStatus(purchase, PurchaseOperationService.INITIAL_STATUS,
                    PAYMENT_UNKNOWN, PAYMENT_APPROVED);
            if (purchase.getPaymentReference() != null
                    && !paymentReference.equals(purchase.getPaymentReference())) {
                throw new IllegalStateException("Payment reference changed for the same operation");
            }
            purchase.recordStatus(PAYMENT_APPROVED, paymentReference, null);
        });
    }

    /**
     * On confirmed approval followed by failed issuance, record compensation
     * intent BEFORE calling reverse. Reversal is technical, not a refund API.
     * A completed ticket can never be reversed by this path.
     */
    public void compensateConfirmedApproval(UUID purchaseId) {
        boolean eligible = Boolean.TRUE.equals(transaction.execute(tx -> {
            Purchase purchase = locked(purchaseId);
            if (PurchaseIssuanceService.COMPLETED_STATUS.equals(purchase.getStatus())
                    || REJECTED.equals(purchase.getStatus()) || COMPENSATED.equals(purchase.getStatus())) {
                return false;
            }
            requireStatus(purchase, PurchaseOperationService.INITIAL_STATUS,
                    PAYMENT_UNKNOWN, PAYMENT_APPROVED, COMPENSATING, COMPENSATION_PENDING);
            if (tickets.findByPurchase_Id(purchaseId).isPresent()) {
                throw new IllegalStateException("Cannot reverse payment for issued ticket");
            }
            purchase.recordStatus(COMPENSATING, purchase.getPaymentReference(), "ISSUANCE_FAILED");
            purchases.saveAndFlush(purchase);
            return true;
        }));
        if (!eligible) return;

        PaymentReversalOutcome outcome;
        try {
            // Explicitly outside any database transaction/lock.
            outcome = gateway.reverse(purchases.findById(purchaseId)
                    .orElseThrow().getPaymentOperationId());
        } catch (RuntimeException error) {
            log.warn("Purchase {} reversal unavailable; recovery required", purchaseId);
            outcome = null;
        }
        if (outcome == PaymentReversalOutcome.REVERSED
                || outcome == PaymentReversalOutcome.ALREADY_REVERSED) {
            markCompensated(purchaseId);
        } else {
            markCompensationPending(purchaseId);
        }
    }

    /**
     * Explicit reconciliation: uses lookup, never authorize. At most
     * maxAttempts durable attempts are allowed without an operator intervention.
     * Returns false when terminal, leased by another worker or exhausted.
     */
    public boolean reconcile(UUID purchaseId) {
        Objects.requireNonNull(purchaseId, "purchaseId is required");
        RecoveryLease lease = acquire(purchaseId);
        if (lease == null) return false;
        try {
            if (PAYMENT_APPROVED.equals(lease.status())) {
                finishApproved(lease);
                return true;
            }

            PaymentStatus lookup;
            try {
                lookup = Objects.requireNonNull(gateway.lookup(lease.paymentOperationId()),
                        "Gateway lookup must return an explicit state");
            } catch (RuntimeException e) {
                log.warn("Purchase {} payment lookup failed; remains recoverable", purchaseId);
                if (COMPENSATING.equals(lease.status())
                        || COMPENSATION_PENDING.equals(lease.status())) {
                    markCompensationPending(purchaseId);
                } else {
                    recordUnknown(purchaseId, "PAYMENT_LOOKUP_FAILED");
                }
                return true;
            }
            if (lookup.state() == PaymentState.REVERSED) {
                markCompensated(purchaseId); // Provider has verified the reversal.
            } else if (COMPENSATING.equals(lease.status())
                    || COMPENSATION_PENDING.equals(lease.status())) {
                if (lookup.state() == PaymentState.APPROVED) {
                    compensateConfirmedApproval(purchaseId);
                } else {
                    markCompensationPending(purchaseId);
                }
            } else if (lookup.state() == PaymentState.REJECTED) {
                recordRejected(purchaseId);
            } else if (lookup.state() == PaymentState.APPROVED) {
                if (lookup.reference() == null || lookup.reference().isBlank()
                        || lookup.reference().length() > 255) {
                    recordUnknown(purchaseId, "PAYMENT_APPROVAL_UNVERIFIABLE");
                } else {
                    try {
                        recordApproved(purchaseId, lookup.reference());
                        issuance.finalizeApproved(purchaseId, lease.paymentOperationId(), lookup.reference());
                    } catch (RuntimeException issuanceFailure) {
                        log.warn("Purchase {} recovered approval but issuance failed", purchaseId);
                        compensateConfirmedApproval(purchaseId);
                    }
                }
            } else {
                // NOT_FOUND, UNKNOWN: never infer failure or reauthorize. In
                // particular, an in-memory provider can forget a real approval.
                recordUnknown(purchaseId, "PAYMENT_UNCONFIRMED");
            }
            return true;
        } finally {
            release(lease);
        }
    }

    /** Safe manual/batch trigger; optional scheduler calls this method. */
    public int reconcileDue(int maxBatchSize, long minimumAgeSeconds) {
        if (maxBatchSize < 1 || maxBatchSize > 100 || minimumAgeSeconds < 0) {
            throw new IllegalArgumentException("Invalid recovery scan bounds");
        }
        Instant now = Instant.now();
        List<UUID> candidates = purchases.findRecoveryCandidates(now.minusSeconds(minimumAgeSeconds),
                now, maxAttempts, PageRequest.of(0, maxBatchSize));
        int attempted = 0;
        for (UUID id : candidates) {
            if (reconcile(id)) attempted++;
        }
        return attempted;
    }

    private void finishApproved(RecoveryLease lease) {
        try {
            if (lease.paymentReference() == null || lease.paymentReference().isBlank()) {
                recordUnknown(lease.purchaseId(), "PAYMENT_APPROVAL_UNVERIFIABLE");
                return;
            }
            issuance.finalizeApproved(lease.purchaseId(), lease.paymentOperationId(),
                    lease.paymentReference());
        } catch (RuntimeException error) {
            log.warn("Purchase {} approved payment could not issue a ticket", lease.purchaseId());
            compensateConfirmedApproval(lease.purchaseId());
        }
    }

    private RecoveryLease acquire(UUID purchaseId) {
        return transaction.execute(tx -> {
            Purchase purchase = locked(purchaseId);
            if (!recoverable(purchase.getStatus())) return null;
            UUID token = UUID.randomUUID();
            Instant now = Instant.now();
            if (!purchase.acquireRecoveryLease(token, now, now.plusSeconds(leaseSeconds), maxAttempts)) {
                if (purchase.getRecoveryAttempts() >= maxAttempts) {
                    log.warn("Purchase {} recovery attempt limit reached", purchaseId);
                }
                return null;
            }
            purchases.saveAndFlush(purchase);
            return new RecoveryLease(purchaseId, purchase.getPaymentOperationId(),
                    purchase.getStatus(), purchase.getPaymentReference(), token);
        });
    }

    private void release(RecoveryLease lease) {
        transaction.executeWithoutResult(tx -> {
            Purchase purchase = locked(lease.purchaseId());
            purchase.releaseRecoveryLease(lease.token());
            purchases.saveAndFlush(purchase);
        });
    }

    private void markCompensated(UUID purchaseId) {
        change(purchaseId, purchase -> {
            if (PurchaseIssuanceService.COMPLETED_STATUS.equals(purchase.getStatus())) return;
            if (tickets.findByPurchase_Id(purchaseId).isPresent()) {
                throw new IllegalStateException("Cannot mark an issued ticket as reversed");
            }
            purchase.recordStatus(COMPENSATED, purchase.getPaymentReference(), null);
        });
    }

    private void markCompensationPending(UUID purchaseId) {
        change(purchaseId, purchase -> {
            if (COMPENSATED.equals(purchase.getStatus())
                    || PurchaseIssuanceService.COMPLETED_STATUS.equals(purchase.getStatus())) return;
            requireStatus(purchase, COMPENSATING, COMPENSATION_PENDING);
            purchase.recordStatus(COMPENSATION_PENDING, purchase.getPaymentReference(),
                    "REVERSAL_UNCONFIRMED");
        });
    }

    private void change(UUID purchaseId, java.util.function.Consumer<Purchase> action) {
        transaction.executeWithoutResult(tx -> {
            Purchase purchase = locked(purchaseId);
            action.accept(purchase);
            purchases.saveAndFlush(purchase);
        });
    }

    private Purchase locked(UUID id) {
        return purchases.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Purchase not found"));
    }

    private static boolean recoverable(String status) {
        return PurchaseOperationService.INITIAL_STATUS.equals(status)
                || PAYMENT_UNKNOWN.equals(status) || PAYMENT_APPROVED.equals(status)
                || COMPENSATING.equals(status) || COMPENSATION_PENDING.equals(status);
    }

    private static void requireStatus(Purchase purchase, String... allowed) {
        for (String status : allowed) {
            if (status.equals(purchase.getStatus())) return;
        }
        throw new IllegalStateException("Invalid purchase recovery state transition");
    }

    private record RecoveryLease(UUID purchaseId, UUID paymentOperationId,
                                 String status, String paymentReference, UUID token) { }
}

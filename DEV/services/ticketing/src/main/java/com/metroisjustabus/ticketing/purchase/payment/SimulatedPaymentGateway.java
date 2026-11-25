package com.metroisjustabus.ticketing.purchase.payment;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * In-process simulator behind a replaceable port (provisional TASK-TKP-08 choice).
 * State is process-local and NOT durable over restart. In particular, this class
 * alone does not satisfy cross-restart payment reconciliation or RF-023 Saga.
 */
@Component
public final class SimulatedPaymentGateway implements PaymentGateway {
    private final SimulatorMode mode;
    private final long latencyMs;
    private final ConcurrentMap<UUID, Operation> operations = new ConcurrentHashMap<>();

    @Autowired
    public SimulatedPaymentGateway(
            @Value("${ticketing.payment.simulator.mode:APPROVE}") SimulatorMode mode,
            @Value("${ticketing.payment.simulator.latency-ms:0}") long latencyMs) {
        this.mode = Objects.requireNonNull(mode, "simulator mode is required");
        if (latencyMs < 0 || latencyMs > 30_000) {
            throw new IllegalArgumentException("simulator latency-ms must be between 0 and 30000");
        }
        this.latencyMs = latencyMs;
    }

    @Override
    public PaymentResult authorize(PaymentRequest request) {
        Objects.requireNonNull(request, "payment request is required");
        AtomicBoolean newOperation = new AtomicBoolean(false);
        Operation entry = operations.compute(request.operationId(), (id, existing) -> {
            if (existing != null) {
                if (existing.request().amount().compareTo(request.amount()) != 0
                        || !existing.request().currency().equals(request.currency())) {
                    throw new IllegalArgumentException("payment operation ID reused with different price or currency");
                }
                return existing;
            }
            newOperation.set(true);
            String reference = "SIM-" + id;
            return switch (mode) {
                case APPROVE -> new Operation(request, PaymentState.APPROVED,
                        PaymentResult.approved(reference), reference);
                case REJECT -> new Operation(request, PaymentState.REJECTED,
                        PaymentResult.rejected(), null);
                case TIMEOUT_BEFORE_PROCESSING -> new Operation(request, PaymentState.UNKNOWN,
                        PaymentResult.unknown(), null);
                case TIMEOUT_AFTER_APPROVAL -> new Operation(request, PaymentState.APPROVED,
                        PaymentResult.unknown(), reference);
            };
        });
        if (newOperation.get() && latencyMs > 0) {
            try {
                Thread.sleep(latencyMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return PaymentResult.unknown();
            }
        }
        // A compensating reversal can never be undone by replaying authorization.
        if (entry.state() == PaymentState.REVERSED || lookup(request.operationId()).state() == PaymentState.REVERSED) {
            return PaymentResult.unknown();
        }
        return entry.initialResult();
    }

    @Override
    public PaymentStatus lookup(UUID operationId) {
        Objects.requireNonNull(operationId, "operationId is required");
        Operation operation = operations.get(operationId);
        return operation == null ? PaymentStatus.missing()
                : new PaymentStatus(operation.state(), operation.reference());
    }

    @Override
    public PaymentReversalOutcome reverse(UUID operationId) {
        Objects.requireNonNull(operationId, "operationId is required");
        AtomicReference<PaymentReversalOutcome> outcome =
                new AtomicReference<>(PaymentReversalOutcome.NOT_FOUND);
        operations.computeIfPresent(operationId, (id, existing) -> {
            if (existing.state() == PaymentState.REVERSED) {
                outcome.set(PaymentReversalOutcome.ALREADY_REVERSED);
                return existing;
            }
            if (existing.state() != PaymentState.APPROVED) {
                outcome.set(PaymentReversalOutcome.NOT_REVERSIBLE);
                return existing;
            }
            outcome.set(PaymentReversalOutcome.REVERSED);
            return new Operation(existing.request(), PaymentState.REVERSED,
                    PaymentResult.unknown(), existing.reference());
        });
        return outcome.get();
    }

    private record Operation(PaymentRequest request, PaymentState state,
                             PaymentResult initialResult, String reference) { }
}

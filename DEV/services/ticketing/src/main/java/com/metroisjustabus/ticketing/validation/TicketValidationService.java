package com.metroisjustabus.ticketing.validation;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.purchase.api.IdempotencyKeyValidator;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import com.metroisjustabus.ticketing.ticket.TicketValidationRules;
import com.metroisjustabus.ticketing.validation.events.ValidationEventOutbox;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Coordinates occurrence resolution and the local ticket acceptance transaction. */
@Service
public class TicketValidationService {

    private final CoreTripOccurrenceClient core;
    private final TicketRepository tickets;
    private final TicketValidationRepository validations;
    private final TicketValidationRules rules;
    private final ValidationEventOutbox outbox;
    private final Clock clock;
    private final TransactionTemplate acceptanceTransaction;

    public TicketValidationService(CoreTripOccurrenceClient core, TicketRepository tickets,
                                   TicketValidationRepository validations, TicketValidationRules rules,
                                   ValidationEventOutbox outbox, @Qualifier("ticketValidationClock") Clock clock,
                                   PlatformTransactionManager transactionManager) {
        this.core = core;
        this.tickets = tickets;
        this.validations = validations;
        this.rules = rules;
        this.outbox = outbox;
        this.clock = clock;
        acceptanceTransaction = new TransactionTemplate(transactionManager);
        acceptanceTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        acceptanceTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Result validate(Request request, UUID operatorId, String idempotencyKey, String jwt, String correlationId) {
        String key = IdempotencyKeyValidator.requireValid(idempotencyKey);
        Optional<Result> existing = replay(request, operatorId, key);
        if (existing.isPresent()) {
            return existing.get();
        }

        UUID occurrenceId = core.resolve(request.plannedTripId(), request.serviceDate(), jwt, correlationId);
        try {
            return acceptanceTransaction.execute(
                    status -> accept(request, operatorId, key, occurrenceId, correlationId));
        } catch (DataIntegrityViolationException exception) {
            // A competing request may have committed the key while this transaction was open.
            // Look it up outside the failed transaction.
            return replay(request, operatorId, key).orElseThrow(() -> exception);
        }
    }

    private Result accept(Request request, UUID operatorId, String key, UUID occurrenceId, String correlationId) {
        Ticket ticket = tickets.findByIdForUpdate(request.ticketId())
                .orElseThrow(() -> TicketingApiException.notFound("TICKET_NOT_FOUND", "Ticket was not found"));

        Optional<Result> existing = replay(request, operatorId, key);
        if (existing.isPresent()) {
            return existing.get();
        }
        if (validations.existsByTicketIdAndOccurrenceId(request.ticketId(), occurrenceId)) {
            throw TicketingApiException.conflict(
                    "TICKET_ALREADY_USED_ON_OCCURRENCE", "Ticket was already used on this trip occurrence");
        }

        Instant validatedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        rules.apply(ticket, validatedAt);
        TicketValidation accepted = validations.saveAndFlush(new TicketValidation(
                request.ticketId(), occurrenceId, request.plannedTripId(), request.serviceDate(),
                operatorId, key, validatedAt));

        if (!outbox.stageAcceptedValidation(accepted.getId(), occurrenceId, correlationId)) {
            throw new IllegalStateException("A new validation event was already staged");
        }
        return Result.from(accepted, false);
    }

    private Optional<Result> replay(Request request, UUID operatorId, String key) {
        return validations.findByOperatorIdAndIdempotencyKey(operatorId, key)
                .map(accepted -> {
                    if (!request.ticketId().equals(accepted.getTicketId())
                            || !request.plannedTripId().equals(accepted.getPlannedTripId())
                            || !request.serviceDate().equals(accepted.getServiceDate())) {
                        throw TicketingApiException.conflict(
                                "IDEMPOTENCY_KEY_REUSED", "Idempotency-Key was already used with another validation request");
                    }
                    return Result.from(accepted, true);
                });
    }

    public record Request(UUID ticketId, UUID plannedTripId, LocalDate serviceDate) { }

    public record Result(UUID validationId, UUID ticketId, UUID occurrenceId, Instant validatedAt,
                         String outcome, boolean replayed) {
        private static Result from(TicketValidation validation, boolean replayed) {
            return new Result(validation.getId(), validation.getTicketId(), validation.getOccurrenceId(),
                    validation.getValidatedAt(), validation.getOutcome(), replayed);
        }
    }
}

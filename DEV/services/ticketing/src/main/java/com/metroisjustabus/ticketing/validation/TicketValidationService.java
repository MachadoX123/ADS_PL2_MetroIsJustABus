package com.metroisjustabus.ticketing.validation;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import com.metroisjustabus.ticketing.purchase.api.IdempotencyKeyValidator;
import com.metroisjustabus.ticketing.ticket.Ticket;
import com.metroisjustabus.ticketing.ticket.TicketRepository;
import com.metroisjustabus.ticketing.ticket.TicketValidationRules;
import com.metroisjustabus.ticketing.validation.CoreTripOccurrenceClient.Occurrence;
import com.metroisjustabus.ticketing.validation.events.ValidationEventOutbox;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Coordinates occurrence resolution and the local ticket acceptance transaction. */
@Service
public class TicketValidationService {

    private static final Duration LEAD_TIME = Duration.ofMinutes(15);
    private static final Duration ARRIVAL_GRACE_PERIOD = Duration.ofMinutes(30);
    private static final int MIN_HISTORY_LIMIT = 1;
    private static final int MAX_HISTORY_LIMIT = 200;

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

        Occurrence occurrence = core.resolve(request.plannedTripId(), request.serviceDate(), jwt, correlationId);
        try {
            return acceptanceTransaction.execute(
                    status -> accept(request, operatorId, key, occurrence, correlationId));
        } catch (DataIntegrityViolationException exception) {
            // A competing request may have committed the key while this transaction was open.
            // Look it up outside the failed transaction.
            return replay(request, operatorId, key).orElseThrow(() -> exception);
        }
    }

    private Result accept(Request request, UUID operatorId, String key, Occurrence occurrence, String correlationId) {
        Ticket ticket = tickets.findByIdForUpdate(request.ticketId())
                .orElseThrow(() -> TicketingApiException.notFound("TICKET_NOT_FOUND", "Ticket was not found"));

        Optional<Result> existing = replay(request, operatorId, key);
        if (existing.isPresent()) {
            return existing.get();
        }
        UUID occurrenceId = occurrence.occurrenceId();
        if (validations.existsByTicketIdAndOccurrenceId(request.ticketId(), occurrenceId)) {
            throw TicketingApiException.conflict(
                    "TICKET_ALREADY_USED_ON_OCCURRENCE", "Ticket was already used on this trip occurrence");
        }

        Instant now = clock.instant();
        requireOpenValidationWindow(occurrence, now);
        Instant validatedAt = now.truncatedTo(ChronoUnit.MICROS);
        rules.apply(ticket, validatedAt);
        TicketValidation accepted = validations.saveAndFlush(new TicketValidation(
                request.ticketId(), occurrenceId, request.plannedTripId(), request.serviceDate(),
                operatorId, key, validatedAt));

        if (!outbox.stageAcceptedValidation(accepted.getId(), occurrenceId, correlationId)) {
            throw new IllegalStateException("A new validation event was already staged");
        }
        return Result.from(accepted, false);
    }

    private static void requireOpenValidationWindow(Occurrence occurrence, Instant validatedAt) {
        if (validatedAt.isBefore(occurrence.scheduledDeparture().minus(LEAD_TIME))) {
            throw TicketingApiException.businessRule(
                    "TRIP_VALIDATION_TOO_EARLY", "Validation opens 15 minutes before scheduled departure");
        }
        if (validatedAt.isAfter(occurrence.scheduledArrival().plus(ARRIVAL_GRACE_PERIOD))) {
            throw TicketingApiException.businessRule(
                    "TRIP_VALIDATION_TOO_LATE", "Validation closes 30 minutes after scheduled arrival");
        }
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

    @Transactional(readOnly = true)
    public List<HistoryItem> queryHistory(HistoryQuery query) {
        if (query.limit() < MIN_HISTORY_LIMIT || query.limit() > MAX_HISTORY_LIMIT) {
            throw TicketingApiException.validation(
                    "limit must be between " + MIN_HISTORY_LIMIT + " and " + MAX_HISTORY_LIMIT);
        }
        if (query.from() != null && query.to() != null && query.from().isAfter(query.to())) {
            throw TicketingApiException.validation("from must not be after to");
        }

        Specification<TicketValidation> spec = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query.ticketId() != null) {
                predicates.add(cb.equal(root.get("ticketId"), query.ticketId()));
            }
            if (query.plannedTripId() != null) {
                predicates.add(cb.equal(root.get("plannedTripId"), query.plannedTripId()));
            }
            if (query.serviceDate() != null) {
                predicates.add(cb.equal(root.get("serviceDate"), query.serviceDate()));
            }
            if (query.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("validatedAt"), query.from()));
            }
            if (query.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("validatedAt"), query.to()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(
                0,
                query.limit(),
                Sort.by(Sort.Order.desc("validatedAt"), Sort.Order.desc("id")));
        List<TicketValidation> records = validations.findAll(spec, pageable).getContent();
        if (records.isEmpty()) {
            return List.of();
        }

        Set<UUID> ticketIds = records.stream()
                .map(TicketValidation::getTicketId)
                .collect(Collectors.toSet());
        Map<UUID, Ticket> ticketsById = tickets.findAllById(ticketIds).stream()
                .collect(Collectors.toMap(Ticket::getId, Function.identity()));

        return records.stream()
                .map(record -> {
                    Ticket ticket = ticketsById.get(record.getTicketId());
                    String typeCode = ticket != null ? ticket.getTicketTypeCodeSnapshot() : null;
                    String typeName = ticket != null ? ticket.getTicketTypeNameSnapshot() : null;
                    return new HistoryItem(
                            record.getId(),
                            record.getTicketId(),
                            typeCode,
                            typeName,
                            record.getOccurrenceId(),
                            record.getPlannedTripId(),
                            record.getServiceDate(),
                            record.getOperatorId(),
                            record.getValidatedAt(),
                            record.getOutcome());
                })
                .toList();
    }

    public record Request(UUID ticketId, UUID plannedTripId, LocalDate serviceDate) { }

    public record HistoryQuery(UUID ticketId, UUID plannedTripId, LocalDate serviceDate,
                               Instant from, Instant to, int limit) { }

    public record HistoryItem(UUID validationId, UUID ticketId, String ticketTypeCode, String ticketTypeName,
                              UUID occurrenceId, UUID plannedTripId, LocalDate serviceDate, UUID operatorId,
                              Instant validatedAt, String outcome) { }

    public record Result(UUID validationId, UUID ticketId, UUID occurrenceId, Instant validatedAt,
                         String outcome, boolean replayed) {
        private static Result from(TicketValidation validation, boolean replayed) {
            return new Result(validation.getId(), validation.getTicketId(), validation.getOccurrenceId(),
                    validation.getValidatedAt(), validation.getOutcome(), replayed);
        }
    }
}

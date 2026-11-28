package com.metroisjustabus.ticketing.validation.events;

import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ValidationEventOutbox {

    private final JdbcTemplate jdbc;

    public ValidationEventOutbox(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Call in the transaction that records the accepted validation.
     * Returns false when the same validation is already staged.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean stageAcceptedValidation(UUID validationId, UUID occurrenceId, String correlationId) {
        Objects.requireNonNull(validationId, "validationId");
        Objects.requireNonNull(occurrenceId, "occurrenceId");

        int inserted = jdbc.update("""
                INSERT INTO validation_event_outbox (id, occurrence_id, correlation_id)
                VALUES (?, ?, ?) ON CONFLICT (id) DO NOTHING
                """, validationId, occurrenceId, correlationId);
        if (inserted == 1) {
            return true;
        }
        UUID originalOccurrence = jdbc.query("""
                SELECT occurrence_id FROM validation_event_outbox WHERE id = ?
                """, rows -> {
                    if (rows.next()) {
                        return rows.getObject(1, UUID.class);
                    }
                    return null;
                }, validationId);
        if (!occurrenceId.equals(originalOccurrence)) {
            throw new IllegalStateException("Accepted validation already staged for a different occurrence");
        }
        return false;
    }
}

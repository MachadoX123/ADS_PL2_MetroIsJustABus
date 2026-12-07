CREATE TABLE ticket_validations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id UUID NOT NULL REFERENCES tickets (id) ON DELETE RESTRICT,
    occurrence_id UUID NOT NULL,
    planned_trip_id UUID NOT NULL,
    service_date DATE NOT NULL,
    operator_id UUID NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    validated_at TIMESTAMPTZ NOT NULL,
    outcome VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_ticket_validations_ticket_occurrence UNIQUE (ticket_id, occurrence_id),
    CONSTRAINT uq_ticket_validations_operator_key UNIQUE (operator_id, idempotency_key),
    CONSTRAINT ck_ticket_validations_key_nonempty CHECK (length(trim(idempotency_key)) > 0),
    CONSTRAINT ck_ticket_validations_outcome_accepted CHECK (outcome = 'ACCEPTED')
);

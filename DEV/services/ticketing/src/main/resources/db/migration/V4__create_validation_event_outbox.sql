-- RF-035: the accepted validation UUID is also the stable event identifier.
CREATE TABLE validation_event_outbox (
    id UUID PRIMARY KEY,
    occurrence_id UUID NOT NULL,
    correlation_id TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMPTZ
);

CREATE INDEX idx_validation_event_outbox_pending
    ON validation_event_outbox (next_attempt_at, created_at, id) WHERE published_at IS NULL;

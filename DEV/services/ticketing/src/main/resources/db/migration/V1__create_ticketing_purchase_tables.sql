-- TASK-TKP-03: purchase catalogue, operations and issued tickets.
-- PostgreSQL 16; all foreign keys remain within ticketing_db.
-- DEC-TKP-01 (one issued ticket per purchase) and DEC-TKP-02 (initial
-- COMPRADO state) are provisional feature decisions pending team review.
-- Fare amounts and durations are intentionally NOT seeded here:
-- catalogue administration and agreed prices are outside this migration.

CREATE TABLE ticket_types (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(40) NOT NULL,
    name VARCHAR(255) NOT NULL,
    price_amount NUMERIC(10, 2) NOT NULL,
    currency_code CHAR(3) NOT NULL,
    journey_limit INTEGER,
    validity_policy VARCHAR(64) NOT NULL,
    is_available BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_ticket_types_code UNIQUE (code),
    CONSTRAINT ck_ticket_types_price_nonnegative CHECK (price_amount >= 0),
    CONSTRAINT ck_ticket_types_journey_limit_positive
        CHECK (journey_limit IS NULL OR journey_limit > 0),
    CONSTRAINT ck_ticket_types_code_nonempty CHECK (length(trim(code)) > 0),
    CONSTRAINT ck_ticket_types_name_nonempty CHECK (length(trim(name)) > 0)
);

CREATE TABLE purchases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    passenger_id UUID NOT NULL, -- External Core identity: NO cross-database FK.
    ticket_type_id UUID NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,
    request_fingerprint VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL, -- Purchase status, NOT ticket state.
    amount_snapshot NUMERIC(10, 2) NOT NULL,
    currency_snapshot CHAR(3) NOT NULL,
    payment_operation_id UUID NOT NULL,
    payment_reference VARCHAR(255),
    last_error_code VARCHAR(80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_purchases_ticket_type FOREIGN KEY (ticket_type_id)
        REFERENCES ticket_types (id),
    CONSTRAINT uq_purchases_passenger_key UNIQUE (passenger_id, idempotency_key),
    CONSTRAINT uq_purchases_payment_operation UNIQUE (payment_operation_id),
    CONSTRAINT ck_purchases_amount_nonnegative CHECK (amount_snapshot >= 0),
    CONSTRAINT ck_purchases_key_nonempty CHECK (length(trim(idempotency_key)) > 0),
    CONSTRAINT ck_purchases_status_nonempty CHECK (length(trim(status)) > 0)
);

CREATE TABLE tickets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    purchase_id UUID NOT NULL,
    ticket_type_id UUID NOT NULL,
    passenger_id UUID NOT NULL, -- Same Core UUID as purchase; no Core DB FK.
    state VARCHAR(32) NOT NULL DEFAULT 'COMPRADO',
    remaining_journeys INTEGER, -- NULL for passes without a journey quota.
    first_validated_at TIMESTAMPTZ, -- NULL until the first accepted validation.
    expires_at TIMESTAMPTZ, -- No invented expiration at issuance.
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tickets_purchase FOREIGN KEY (purchase_id)
        REFERENCES purchases (id),
    CONSTRAINT fk_tickets_ticket_type FOREIGN KEY (ticket_type_id)
        REFERENCES ticket_types (id),
    CONSTRAINT uq_tickets_purchase UNIQUE (purchase_id),
    CONSTRAINT ck_tickets_valid_state CHECK (
        state IN ('COMPRADO', 'ATIVO', 'ESGOTADO', 'EXPIRADO', 'CANCELADO')
    ),
    CONSTRAINT ck_tickets_remaining_nonnegative CHECK (
        remaining_journeys IS NULL OR remaining_journeys >= 0
    )
);

-- The unique constraints already supply indexes for idempotency, payment
-- operation identity, ticket-type code and one ticket per purchase.
CREATE INDEX idx_purchases_passenger_created
    ON purchases (passenger_id, created_at DESC);
CREATE INDEX idx_purchases_status_updated
    ON purchases (status, updated_at);
CREATE INDEX idx_tickets_passenger_created
    ON tickets (passenger_id, created_at DESC);

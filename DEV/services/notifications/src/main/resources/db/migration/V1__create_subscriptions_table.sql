-- V1: subscriptions table (RF-038, RF-039, RF-040)
CREATE TABLE IF NOT EXISTS subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    passenger_id UUID NOT NULL,
    target_type VARCHAR(20) NOT NULL CHECK (target_type IN ('LINE', 'STOP', 'TRIP', 'OCCURRENCE')),
    target_id UUID NOT NULL,
    occurrence_date DATE,
    active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX idx_subscriptions_unique
    ON subscriptions (passenger_id, target_type, target_id, COALESCE(occurrence_date, '0001-01-01'::date));

CREATE INDEX idx_subscriptions_passenger ON subscriptions (passenger_id) WHERE active = true;
CREATE INDEX idx_subscriptions_target ON subscriptions (target_type, target_id) WHERE active = true;

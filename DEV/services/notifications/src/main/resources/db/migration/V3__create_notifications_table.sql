-- V3: notifications table (RF-046, RF-047) — dedup on (event_id, passenger_id, channel)
CREATE TABLE IF NOT EXISTS notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    passenger_id UUID NOT NULL,
    event_id UUID NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    channel VARCHAR(20) NOT NULL CHECK (channel IN ('IN_APP', 'EMAIL')),
    title VARCHAR(255) NOT NULL,
    body TEXT NOT NULL,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX idx_notifications_dedup
    ON notifications (event_id, passenger_id, channel);

CREATE INDEX idx_notifications_passenger ON notifications (passenger_id, created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications (passenger_id) WHERE read_at IS NULL;

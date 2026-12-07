-- V2: notification_preferences table (RF-041)
CREATE TABLE IF NOT EXISTS notification_preferences (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    passenger_id UUID NOT NULL UNIQUE,
    channels JSONB NOT NULL DEFAULT '["IN_APP"]'::jsonb,
    event_types JSONB NOT NULL DEFAULT '["DISRUPTION_CREATED","DISRUPTION_UPDATED","DISRUPTION_RESOLVED","SCHEDULE_CHANGED","OCCUPANCY_ALERT"]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

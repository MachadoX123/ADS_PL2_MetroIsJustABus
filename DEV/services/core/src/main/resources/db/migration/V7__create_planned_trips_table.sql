-- Create planned_trips table for Fake Metro network
CREATE TYPE direction_enum AS ENUM ('OUTBOUND', 'INBOUND', 'CIRCULAR');

CREATE TABLE IF NOT EXISTS planned_trips (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    schedule_id UUID NOT NULL REFERENCES schedules(id) ON DELETE CASCADE,
    trip_number VARCHAR(50) NOT NULL,
    capacity INTEGER NOT NULL DEFAULT 0,
    direction direction_enum NOT NULL DEFAULT 'OUTBOUND',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Create unique constraint for trip number within a schedule
CREATE UNIQUE INDEX IF NOT EXISTS idx_planned_trips_unique ON planned_trips(schedule_id, trip_number);

-- Create indexes for faster lookups
CREATE INDEX IF NOT EXISTS idx_planned_trips_schedule_id ON planned_trips(schedule_id);
CREATE INDEX IF NOT EXISTS idx_planned_trips_trip_number ON planned_trips(trip_number);

-- Create trigger to update updated_at on row update
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

DROP TRIGGER IF EXISTS update_planned_trips_updated_at ON planned_trips;
CREATE TRIGGER update_planned_trips_updated_at
    BEFORE UPDATE ON planned_trips
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

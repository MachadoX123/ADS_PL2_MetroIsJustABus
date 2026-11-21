-- Create trip_stop_times table for expected times at each stop
CREATE TABLE IF NOT EXISTS trip_stop_times (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    planned_trip_id UUID NOT NULL REFERENCES planned_trips(id) ON DELETE CASCADE,
    stop_id UUID NOT NULL REFERENCES stops(id) ON DELETE CASCADE,
    expected_time TIME NOT NULL,
    sequence_number INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Create unique constraint to prevent duplicate stop times in a trip
CREATE UNIQUE INDEX IF NOT EXISTS idx_trip_stop_times_unique ON trip_stop_times(planned_trip_id, stop_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_trip_stop_times_sequence ON trip_stop_times(planned_trip_id, sequence_number);

-- Create indexes for faster lookups
CREATE INDEX IF NOT EXISTS idx_trip_stop_times_planned_trip_id ON trip_stop_times(planned_trip_id);
CREATE INDEX IF NOT EXISTS idx_trip_stop_times_stop_id ON trip_stop_times(stop_id);

-- Create trigger to update updated_at on row update
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

DROP TRIGGER IF EXISTS update_trip_stop_times_updated_at ON trip_stop_times;
CREATE TRIGGER update_trip_stop_times_updated_at
    BEFORE UPDATE ON trip_stop_times
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

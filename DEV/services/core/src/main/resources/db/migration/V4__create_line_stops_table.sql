-- Create join table for line-stop relationships with sequence ordering
CREATE TABLE IF NOT EXISTS line_stops (
    line_id UUID NOT NULL REFERENCES lines(id) ON DELETE CASCADE,
    stop_id UUID NOT NULL REFERENCES stops(id) ON DELETE CASCADE,
    sequence_number INTEGER NOT NULL,
    PRIMARY KEY (line_id, stop_id)
);

-- Create unique constraint to prevent duplicate stop assignments in a line
CREATE UNIQUE INDEX IF NOT EXISTS idx_line_stops_unique ON line_stops(line_id, sequence_number);

-- Create indexes for faster lookups
CREATE INDEX IF NOT EXISTS idx_line_stops_line_id ON line_stops(line_id);
CREATE INDEX IF NOT EXISTS idx_line_stops_stop_id ON line_stops(stop_id);

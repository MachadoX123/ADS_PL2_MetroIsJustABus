-- Flyway migration: V13__create_disruptions_table.sql
-- Table: disruptions (core_db)
-- Traceability: RF-007, RF-008, RF-009, RF-011, RF-013

CREATE TABLE IF NOT EXISTS disruptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    type VARCHAR(20) NOT NULL CHECK (type IN ('DELAY', 'CANCELLATION', 'DIVERSION', 'OTHER')),
    message TEXT NOT NULL,
    scope_type VARCHAR(20) NOT NULL CHECK (scope_type IN ('LINE', 'STOPS', 'TRIPS', 'PERIOD')),
    line_id UUID REFERENCES lines(id) ON DELETE CASCADE,
    stop_ids JSONB,
    planned_trip_id UUID REFERENCES planned_trips(id) ON DELETE CASCADE,
    start_time TIMESTAMP WITH TIME ZONE,
    end_time TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'RESOLVED')),
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_by UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Scope-specific field constraints (RF-008)
    CONSTRAINT chk_scope_line CHECK (
        (scope_type = 'LINE' AND line_id IS NOT NULL AND stop_ids IS NULL AND planned_trip_id IS NULL)
        OR (scope_type != 'LINE')
    ),
    CONSTRAINT chk_scope_stops CHECK (
        (scope_type = 'STOPS' AND stop_ids IS NOT NULL AND jsonb_array_length(stop_ids) > 0
         AND line_id IS NULL AND planned_trip_id IS NULL)
        OR (scope_type != 'STOPS')
    ),
    CONSTRAINT chk_scope_trips CHECK (
        (scope_type = 'TRIPS' AND planned_trip_id IS NOT NULL AND line_id IS NULL AND stop_ids IS NULL)
        OR (scope_type != 'TRIPS')
    ),
    CONSTRAINT chk_scope_period CHECK (
        (scope_type = 'PERIOD' AND start_time IS NOT NULL AND end_time IS NOT NULL AND end_time > start_time)
        OR (scope_type != 'PERIOD')
    ),
    -- RESOLVED status must have resolved_at set
    CONSTRAINT chk_resolved_at CHECK (
        (status = 'RESOLVED' AND resolved_at IS NOT NULL)
        OR (status != 'RESOLVED')
    )
);

-- Indexes for common queries
CREATE INDEX IF NOT EXISTS idx_disruptions_status ON disruptions(status);
CREATE INDEX IF NOT EXISTS idx_disruptions_line_id ON disruptions(line_id) WHERE line_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_disruptions_planned_trip_id ON disruptions(planned_trip_id) WHERE planned_trip_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_disruptions_created_by ON disruptions(created_by);

-- GIN index for JSONB stop_ids array containment queries (RF-008 STOPS scope)
CREATE INDEX IF NOT EXISTS idx_disruptions_stop_ids_gin ON disruptions USING GIN (stop_ids);

-- Trigger to auto-update updated_at
DROP TRIGGER IF EXISTS update_disruptions_updated_at ON disruptions;
CREATE TRIGGER update_disruptions_updated_at
    BEFORE UPDATE ON disruptions
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

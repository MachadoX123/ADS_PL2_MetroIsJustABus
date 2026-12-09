-- Flyway migration: V20__preserve_disruption_history.sql
-- Preserves full immutable disruption revision history and removes cascading deletes (RF-055).

-- 1. Replace ON DELETE CASCADE foreign keys on disruptions with ON DELETE RESTRICT
DO $$
DECLARE
    fk_name TEXT;
BEGIN
    FOR fk_name IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'disruptions'::regclass
          AND contype = 'f'
          AND (
              confrelid = 'lines'::regclass
              OR confrelid = 'planned_trips'::regclass
          )
    LOOP
        EXECUTE format('ALTER TABLE disruptions DROP CONSTRAINT %I', fk_name);
    END LOOP;
END $$;

ALTER TABLE disruptions
    ADD CONSTRAINT fk_disruptions_line
        FOREIGN KEY (line_id) REFERENCES lines(id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_disruptions_planned_trip
        FOREIGN KEY (planned_trip_id) REFERENCES planned_trips(id) ON DELETE RESTRICT;

-- 2. Append-only revision history table for disruptions (RF-055)
CREATE TABLE IF NOT EXISTS disruption_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    disruption_id UUID NOT NULL REFERENCES disruptions(id) ON DELETE RESTRICT,
    version INTEGER NOT NULL CHECK (version >= 1),
    event_type VARCHAR(20) NOT NULL CHECK (event_type IN ('CREATED', 'UPDATED', 'RESOLVED', 'BASELINE')),
    type VARCHAR(20) NOT NULL CHECK (type IN ('DELAY', 'CANCELLATION', 'DIVERSION', 'OTHER')),
    message TEXT NOT NULL,
    scope_type VARCHAR(20) NOT NULL CHECK (scope_type IN ('LINE', 'STOPS', 'TRIPS', 'PERIOD')),
    line_id UUID,
    line_name VARCHAR(255),
    stop_ids JSONB,
    planned_trip_id UUID,
    planned_trip_label VARCHAR(255),
    start_time TIMESTAMP WITH TIME ZONE,
    end_time TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'RESOLVED')),
    resolved_at TIMESTAMP WITH TIME ZONE,
    changed_by UUID REFERENCES users(id) ON DELETE RESTRICT,
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_disruption_history_disruption_version UNIQUE (disruption_id, version)
);

CREATE INDEX IF NOT EXISTS idx_disruption_history_disruption_version
    ON disruption_history (disruption_id, version ASC);
CREATE INDEX IF NOT EXISTS idx_disruption_history_changed_at
    ON disruption_history (changed_at DESC);

-- 3. Backfill any pre-existing disruptions so upgrades from V19 retain their baseline revision.
-- Uses dedicated BASELINE event_type; changed_by is NULL when the author of a later edit/resolution is unknown.
INSERT INTO disruption_history (
    disruption_id,
    version,
    event_type,
    type,
    message,
    scope_type,
    line_id,
    line_name,
    stop_ids,
    planned_trip_id,
    planned_trip_label,
    start_time,
    end_time,
    status,
    resolved_at,
    changed_by,
    changed_at,
    created_at,
    updated_at
)
SELECT
    d.id,
    1,
    'BASELINE',
    d.type,
    d.message,
    d.scope_type,
    d.line_id,
    l.name,
    d.stop_ids,
    d.planned_trip_id,
    CASE
        WHEN pt.id IS NOT NULL THEN
            COALESCE(s.name || ' — ', '') || 'Trip ' || pt.trip_number || ' (' || pt.direction || ')'
        ELSE NULL
    END,
    d.start_time,
    d.end_time,
    d.status,
    d.resolved_at,
    CASE
        WHEN d.status = 'ACTIVE' AND d.updated_at = d.created_at THEN d.created_by
        ELSE NULL
    END,
    COALESCE(d.resolved_at, d.updated_at, d.created_at),
    d.created_at,
    d.updated_at
FROM disruptions d
LEFT JOIN lines l ON l.id = d.line_id
LEFT JOIN planned_trips pt ON pt.id = d.planned_trip_id
LEFT JOIN schedules s ON s.id = pt.schedule_id
WHERE NOT EXISTS (
    SELECT 1 FROM disruption_history dh WHERE dh.disruption_id = d.id
);

-- 4. Enforce append-only immutability at the database level
CREATE OR REPLACE FUNCTION prevent_disruption_history_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Historical records in % cannot be modified or deleted (RF-055)', TG_TABLE_NAME
        USING ERRCODE = '23001';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_prevent_disruption_history_mutation ON disruption_history;
CREATE TRIGGER trg_prevent_disruption_history_mutation
    BEFORE UPDATE OR DELETE ON disruption_history
    FOR EACH ROW
    EXECUTE FUNCTION prevent_disruption_history_mutation();

DROP TRIGGER IF EXISTS trg_prevent_disruption_delete ON disruptions;
CREATE TRIGGER trg_prevent_disruption_delete
    BEFORE DELETE ON disruptions
    FOR EACH ROW
    EXECUTE FUNCTION prevent_disruption_history_mutation();

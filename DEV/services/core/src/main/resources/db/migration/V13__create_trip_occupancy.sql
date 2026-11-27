-- RF-034: one dated occurrence per planned trip and one record per accepted validation.
CREATE TABLE trip_occurrences (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    planned_trip_id UUID NOT NULL REFERENCES planned_trips (id) ON DELETE RESTRICT,
    service_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_trip_occurrences_planned_trip_date UNIQUE (planned_trip_id, service_date)
);

CREATE TABLE trip_occupancy_validations (
    id UUID PRIMARY KEY,
    occurrence_id UUID NOT NULL REFERENCES trip_occurrences (id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_trip_occupancy_validations_occurrence_id
    ON trip_occupancy_validations (occurrence_id);

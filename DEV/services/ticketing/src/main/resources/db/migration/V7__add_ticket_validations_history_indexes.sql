-- RF-056: Indexes supporting reverse-chronological staff validation history queries
-- without full table scans across ticket_validations.
CREATE INDEX IF NOT EXISTS idx_ticket_validations_validated_at_id_desc
    ON ticket_validations (validated_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_ticket_validations_service_date_validated_at_desc
    ON ticket_validations (service_date, validated_at DESC);

CREATE INDEX IF NOT EXISTS idx_ticket_validations_planned_trip_validated_at_desc
    ON ticket_validations (planned_trip_id, validated_at DESC);

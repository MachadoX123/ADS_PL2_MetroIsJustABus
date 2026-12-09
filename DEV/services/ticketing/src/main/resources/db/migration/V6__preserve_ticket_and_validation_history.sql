-- Flyway migration: V6__preserve_ticket_and_validation_history.sql
-- Preserves immutable ticket type snapshots on issued tickets and prevents deletion/mutation
-- of historical purchases, tickets, and validations (RF-055).

ALTER TABLE tickets
    ADD COLUMN IF NOT EXISTS ticket_type_code_snapshot VARCHAR(40),
    ADD COLUMN IF NOT EXISTS ticket_type_name_snapshot VARCHAR(255),
    ADD COLUMN IF NOT EXISTS validity_policy_snapshot VARCHAR(64);

UPDATE tickets t
SET
    ticket_type_code_snapshot = COALESCE(t.ticket_type_code_snapshot, tt.code),
    ticket_type_name_snapshot = COALESCE(t.ticket_type_name_snapshot, tt.name),
    validity_policy_snapshot = COALESCE(t.validity_policy_snapshot, tt.validity_policy)
FROM ticket_types tt
WHERE tt.id = t.ticket_type_id
  AND (
      t.ticket_type_code_snapshot IS NULL
      OR t.ticket_type_name_snapshot IS NULL
      OR t.validity_policy_snapshot IS NULL
  );

ALTER TABLE tickets
    ALTER COLUMN ticket_type_code_snapshot SET NOT NULL,
    ALTER COLUMN ticket_type_name_snapshot SET NOT NULL,
    ALTER COLUMN validity_policy_snapshot SET NOT NULL;

-- Auto-populate ticket type snapshot columns if omitted by direct SQL inserts
CREATE OR REPLACE FUNCTION populate_ticket_type_snapshot()
RETURNS TRIGGER AS $$
DECLARE
    tt_code VARCHAR(40);
    tt_name VARCHAR(255);
    tt_policy VARCHAR(64);
BEGIN
    IF NEW.ticket_type_code_snapshot IS NULL
       OR NEW.ticket_type_name_snapshot IS NULL
       OR NEW.validity_policy_snapshot IS NULL THEN
        SELECT code, name, validity_policy
        INTO tt_code, tt_name, tt_policy
        FROM ticket_types
        WHERE id = NEW.ticket_type_id;

        NEW.ticket_type_code_snapshot := COALESCE(NEW.ticket_type_code_snapshot, tt_code);
        NEW.ticket_type_name_snapshot := COALESCE(NEW.ticket_type_name_snapshot, tt_name);
        NEW.validity_policy_snapshot := COALESCE(NEW.validity_policy_snapshot, tt_policy);
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_populate_ticket_type_snapshot ON tickets;
CREATE TRIGGER trg_populate_ticket_type_snapshot
    BEFORE INSERT ON tickets
    FOR EACH ROW
    EXECUTE FUNCTION populate_ticket_type_snapshot();

-- Prevent deletion of historical purchases, tickets, and validations, and mutation of validations (RF-055)
CREATE OR REPLACE FUNCTION prevent_ticketing_history_loss()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Historical records in % cannot be modified or deleted (RF-055)', TG_TABLE_NAME
        USING ERRCODE = '23001';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_prevent_ticket_validation_mutation ON ticket_validations;
CREATE TRIGGER trg_prevent_ticket_validation_mutation
    BEFORE UPDATE OR DELETE ON ticket_validations
    FOR EACH ROW
    EXECUTE FUNCTION prevent_ticketing_history_loss();

DROP TRIGGER IF EXISTS trg_prevent_ticket_delete ON tickets;
CREATE TRIGGER trg_prevent_ticket_delete
    BEFORE DELETE ON tickets
    FOR EACH ROW
    EXECUTE FUNCTION prevent_ticketing_history_loss();

DROP TRIGGER IF EXISTS trg_prevent_purchase_delete ON purchases;
CREATE TRIGGER trg_prevent_purchase_delete
    BEFORE DELETE ON purchases
    FOR EACH ROW
    EXECUTE FUNCTION prevent_ticketing_history_loss();

-- Protect immutable ticket identity and snapshot columns against UPDATE while allowing lifecycle transitions
CREATE OR REPLACE FUNCTION prevent_ticket_immutable_columns_mutation()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.purchase_id IS DISTINCT FROM OLD.purchase_id
       OR NEW.passenger_id IS DISTINCT FROM OLD.passenger_id
       OR NEW.ticket_type_id IS DISTINCT FROM OLD.ticket_type_id
       OR NEW.ticket_type_code_snapshot IS DISTINCT FROM OLD.ticket_type_code_snapshot
       OR NEW.ticket_type_name_snapshot IS DISTINCT FROM OLD.ticket_type_name_snapshot
       OR NEW.validity_policy_snapshot IS DISTINCT FROM OLD.validity_policy_snapshot THEN
        RAISE EXCEPTION 'Immutable ticket identity or snapshot columns cannot be modified (RF-055)'
            USING ERRCODE = '23001';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_prevent_ticket_immutable_columns_mutation ON tickets;
CREATE TRIGGER trg_prevent_ticket_immutable_columns_mutation
    BEFORE UPDATE ON tickets
    FOR EACH ROW
    EXECUTE FUNCTION prevent_ticket_immutable_columns_mutation();

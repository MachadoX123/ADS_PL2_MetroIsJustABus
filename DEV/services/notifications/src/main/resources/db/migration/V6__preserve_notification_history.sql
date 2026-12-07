-- Flyway migration: V6__preserve_notification_history.sql
-- Removes ON DELETE CASCADE on notification_deliveries and prevents deletion or content mutation
-- of historical notifications, deliveries, and dead-letter entries (RF-055).

-- 1. Replace ON DELETE CASCADE on notification_deliveries.notification_id with ON DELETE RESTRICT
DO $$
DECLARE
    fk_name TEXT;
BEGIN
    FOR fk_name IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'notification_deliveries'::regclass
          AND contype = 'f'
          AND confrelid = 'notifications'::regclass
    LOOP
        EXECUTE format('ALTER TABLE notification_deliveries DROP CONSTRAINT %I', fk_name);
    END LOOP;
END $$;

ALTER TABLE notification_deliveries
    ADD CONSTRAINT fk_notification_deliveries_notification
        FOREIGN KEY (notification_id) REFERENCES notifications(id) ON DELETE RESTRICT;

-- 2. Prevent deletion of historical notifications, deliveries, and DLQ records
CREATE OR REPLACE FUNCTION prevent_notification_history_delete()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Historical records in % cannot be deleted (RF-055)', TG_TABLE_NAME
        USING ERRCODE = '23001';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_prevent_notifications_delete ON notifications;
CREATE TRIGGER trg_prevent_notifications_delete
    BEFORE DELETE ON notifications
    FOR EACH ROW
    EXECUTE FUNCTION prevent_notification_history_delete();

DROP TRIGGER IF EXISTS trg_prevent_notification_deliveries_delete ON notification_deliveries;
CREATE TRIGGER trg_prevent_notification_deliveries_delete
    BEFORE DELETE ON notification_deliveries
    FOR EACH ROW
    EXECUTE FUNCTION prevent_notification_history_delete();

DROP TRIGGER IF EXISTS trg_prevent_dlq_delete ON dead_letter_queue;
CREATE TRIGGER trg_prevent_dlq_delete
    BEFORE DELETE ON dead_letter_queue
    FOR EACH ROW
    EXECUTE FUNCTION prevent_notification_history_delete();

-- 3. Preserve immutable notification content (only read_at and updated_at may change)
CREATE OR REPLACE FUNCTION prevent_notification_content_mutation()
RETURNS TRIGGER AS $$
BEGIN
    IF NEW.passenger_id IS DISTINCT FROM OLD.passenger_id
       OR NEW.event_id IS DISTINCT FROM OLD.event_id
       OR NEW.event_type IS DISTINCT FROM OLD.event_type
       OR NEW.channel IS DISTINCT FROM OLD.channel
       OR NEW.title IS DISTINCT FROM OLD.title
       OR NEW.body IS DISTINCT FROM OLD.body THEN
        RAISE EXCEPTION 'Notification historical payload cannot be mutated (RF-055)'
            USING ERRCODE = '23001';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_prevent_notification_content_mutation ON notifications;
CREATE TRIGGER trg_prevent_notification_content_mutation
    BEFORE UPDATE ON notifications
    FOR EACH ROW
    EXECUTE FUNCTION prevent_notification_content_mutation();

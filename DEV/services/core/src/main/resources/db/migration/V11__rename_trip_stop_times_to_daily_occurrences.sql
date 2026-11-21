-- Rename trip_stop_times to daily_occurrences to match RF-006 naming (Schedule -> Planned Trip -> Daily Occurrence)
ALTER TABLE trip_stop_times RENAME TO daily_occurrences;

-- Rename indexes
ALTER INDEX idx_trip_stop_times_planned_trip_id RENAME TO idx_daily_occurrences_planned_trip_id;
ALTER INDEX idx_trip_stop_times_stop_id RENAME TO idx_daily_occurrences_stop_id;
ALTER INDEX idx_trip_stop_times_sequence RENAME TO idx_daily_occurrences_trip_sequence;
ALTER INDEX idx_trip_stop_times_unique RENAME TO idx_daily_occurrences_trip_stop;

-- Rename trigger
DROP TRIGGER IF EXISTS update_trip_stop_times_updated_at ON daily_occurrences;
CREATE TRIGGER update_daily_occurrences_updated_at
    BEFORE UPDATE ON daily_occurrences
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

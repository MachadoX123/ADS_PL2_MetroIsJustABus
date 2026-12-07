-- RF-049: retire planned trips without deleting dated occurrences or occupancy history.
ALTER TABLE planned_trips ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

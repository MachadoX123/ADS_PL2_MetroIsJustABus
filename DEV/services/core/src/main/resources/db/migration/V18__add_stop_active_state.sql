-- RF-048: preserve stop IDs and historical references when retiring a stop.
ALTER TABLE stops ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

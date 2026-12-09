-- Run ONCE against the database BEFORE starting the new version of the app.
-- Replaces appointments.duration_minutes with appointments.end_time.
-- (spring.jpa.hibernate.ddl-auto=update cannot backfill a NOT NULL column or drop an old one.)

BEGIN;

ALTER TABLE appointments ADD COLUMN IF NOT EXISTS end_time timestamp(6);

-- Backfill existing rows from the old duration
UPDATE appointments
SET end_time = "time" + (duration_minutes * INTERVAL '1 minute')
WHERE end_time IS NULL;

ALTER TABLE appointments ALTER COLUMN end_time SET NOT NULL;
ALTER TABLE appointments DROP COLUMN IF EXISTS duration_minutes;

COMMIT;

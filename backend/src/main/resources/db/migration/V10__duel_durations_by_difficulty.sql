-- Existing rooms retain their original duration. New rooms must supply it explicitly.
ALTER TABLE duels
    ALTER COLUMN duration_seconds DROP DEFAULT,
    DROP CONSTRAINT duels_duration_seconds_check,
    ADD CONSTRAINT duels_duration_seconds_check CHECK (duration_seconds IN (480, 960, 1440));

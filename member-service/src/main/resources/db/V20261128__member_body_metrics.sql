-- Additive migration for pulsefit_members. Existing member rows stay in place.
ALTER TABLE members ALTER COLUMN email DROP NOT NULL;
ALTER TABLE members ADD COLUMN IF NOT EXISTS gender varchar(32);
ALTER TABLE members ADD COLUMN IF NOT EXISTS height_cm numeric(5,1);
ALTER TABLE members ADD COLUMN IF NOT EXISTS weight_kg numeric(5,1);
ALTER TABLE members ADD COLUMN IF NOT EXISTS bmi numeric(4,1);

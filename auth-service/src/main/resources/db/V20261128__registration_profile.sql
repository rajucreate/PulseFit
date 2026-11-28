-- Additive migration for pulsefit_auth. Does not delete user rows.
ALTER TABLE users ADD COLUMN IF NOT EXISTS username varchar(20);
ALTER TABLE users ADD COLUMN IF NOT EXISTS phone varchar(10);
ALTER TABLE users ALTER COLUMN email DROP NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_users_username_ci ON users (lower(username));
CREATE UNIQUE INDEX IF NOT EXISTS uk_users_phone ON users (phone) WHERE phone IS NOT NULL;
DROP TABLE IF EXISTS claim_tokens;

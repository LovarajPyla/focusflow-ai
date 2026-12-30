-- Standalone email verification OTP state and per-user IANA timezone preference.

ALTER TABLE app_users ADD COLUMN IF NOT EXISTS timezone varchar(64) NOT NULL DEFAULT 'UTC';
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS verify_otp_hash varchar(255);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS verify_otp_expires_at timestamptz;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS verify_otp_attempts integer NOT NULL DEFAULT 0;

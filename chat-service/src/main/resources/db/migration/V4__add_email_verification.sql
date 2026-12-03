ALTER TABLE tbl_user
    ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS verification_code VARCHAR(16),
    ADD COLUMN IF NOT EXISTS verification_code_expires_at TIMESTAMP(6);

UPDATE tbl_user
SET email_verified = TRUE
WHERE status = 'ACTIVE';

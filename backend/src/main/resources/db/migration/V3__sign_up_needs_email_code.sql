-- Signing up now takes the emailed code first: an account is only created by someone who can read
-- the address. Until then the sign-up waits here.
CREATE TABLE pending_sign_up (
    id         UUID        PRIMARY KEY,
    email      TEXT        NOT NULL,
    code_hash  TEXT        NOT NULL,
    attempts   INTEGER     NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pending_sign_up_email_key UNIQUE (email)
);

-- Codes for verifying the address of an existing account are no longer issued.
DELETE FROM email_code WHERE purpose = 'VERIFY_EMAIL';

-- Accounts from before this change whose address was never proven. Nobody showed they own the
-- address, so under the new rule these accounts would not exist. (Production has none.)
DELETE FROM app_user WHERE email IS NOT NULL AND email_verified_at IS NULL;

-- From here on, an address stored on an account is one its owner has proven.
ALTER TABLE app_user
    ADD CONSTRAINT app_user_email_is_verified CHECK (email IS NULL OR email_verified_at IS NOT NULL);

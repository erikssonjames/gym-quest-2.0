-- Identity: accounts, social logins, auth sessions and the short codes sent by email.

-- "user" is a reserved word in SQL, hence app_user.
CREATE TABLE app_user (
    id                    UUID        PRIMARY KEY,
    -- Lower-cased. NULL when a social provider did not share one.
    email                 TEXT,
    email_verified_at     TIMESTAMPTZ,
    -- NULL for accounts that only sign in with Google or Apple.
    password_hash         TEXT,
    -- Lower-cased handle, chosen after sign-up. NULL until then.
    username              TEXT,
    display_name          TEXT,
    -- Consecutive wrong passwords, and the lock they lead to.
    failed_logins         INTEGER     NOT NULL DEFAULT 0,
    locked_until          TIMESTAMPTZ,
    -- Set when the user asks for deletion. The row is erased once purge_after has passed.
    deletion_requested_at TIMESTAMPTZ,
    purge_after           TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL,
    updated_at            TIMESTAMPTZ NOT NULL,
    version               INTEGER     NOT NULL DEFAULT 0,
    CONSTRAINT app_user_email_key UNIQUE (email),
    CONSTRAINT app_user_username_key UNIQUE (username)
);

CREATE INDEX app_user_purge_after_idx ON app_user (purge_after) WHERE purge_after IS NOT NULL;

CREATE TABLE user_role (
    user_id UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    role    TEXT NOT NULL,
    PRIMARY KEY (user_id, role)
);

CREATE TABLE social_login (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    provider   TEXT        NOT NULL,
    -- The provider's own id for the person ("sub" in the ID token).
    subject    TEXT        NOT NULL,
    email      TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT social_login_provider_subject_key UNIQUE (provider, subject)
);

CREATE INDEX social_login_user_id_idx ON social_login (user_id);

-- One row per signed-in device. The refresh token itself is never stored, only its hash.
CREATE TABLE auth_session (
    id                          UUID        PRIMARY KEY,
    user_id                     UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    refresh_token_hash          TEXT        NOT NULL,
    -- The token that was replaced last, accepted for a short while in case the reply to a refresh was lost.
    previous_refresh_token_hash TEXT,
    rotated_at                  TIMESTAMPTZ,
    device_name                 TEXT,
    platform                    TEXT,
    app_version                 TEXT,
    created_at                  TIMESTAMPTZ NOT NULL,
    last_seen_at                TIMESTAMPTZ NOT NULL,
    expires_at                  TIMESTAMPTZ NOT NULL,
    revoked_at                  TIMESTAMPTZ
);

CREATE INDEX auth_session_user_id_idx ON auth_session (user_id);
CREATE INDEX auth_session_expires_at_idx ON auth_session (expires_at);

-- A code typed into the app to verify an email address or reset a password. At most one per user and purpose.
CREATE TABLE email_code (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    purpose    TEXT        NOT NULL,
    code_hash  TEXT        NOT NULL,
    attempts   INTEGER     NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT email_code_user_purpose_key UNIQUE (user_id, purpose)
);

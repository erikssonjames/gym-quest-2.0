-- Notifications: what a player is told about, the phones a push goes to, and what each player
-- wants pushed.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. Notifications
-- erases a user's rows when it hears that the account was purged.
--
-- docs/decisions/0029 has the reasoning.

-- One thing a player was told. The list of these is what the app shows; a push is the same
-- sentence sent to the phone, and is not kept. The backend names it (UUIDv7), so the newest has
-- the highest id.
CREATE TABLE notification (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL,
    -- FOLLOW_REQUEST, NEW_FOLLOWER, FOLLOW_ACCEPTED, REACTION, COMMENT, BADGE, REVIEW or SANCTION.
    kind       TEXT        NOT NULL,
    -- The player who did it, where somebody did.
    actor_id   UUID,
    -- What it says, as a sentence to show as it is.
    text       TEXT        NOT NULL,
    -- Where a tap on it leads: POST, PLAYER, FOLLOW_REQUESTS, BADGES, QUESTS, LEADERBOARDS,
    -- SESSION or STANDING, and for a post, a player or a session which one.
    target     TEXT        NOT NULL,
    target_id  UUID,
    -- Names the thing it is about, so that an event heard twice tells the player once.
    dedupe_key TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    read_at    TIMESTAMPTZ,
    CONSTRAINT notification_dedupe_key UNIQUE (user_id, dedupe_key)
);

CREATE INDEX notification_user_idx ON notification (user_id, id DESC);
CREATE INDEX notification_actor_idx ON notification (actor_id) WHERE actor_id IS NOT NULL;

-- Which notifications a player wants pushed to their phone. No row means all of them. The list
-- in the app holds every notification either way.
CREATE TABLE notification_settings (
    -- The user's id.
    id         UUID        PRIMARY KEY,
    follows    BOOLEAN     NOT NULL,
    reactions  BOOLEAN     NOT NULL,
    comments   BOOLEAN     NOT NULL,
    rewards    BOOLEAN     NOT NULL,
    reviews    BOOLEAN     NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

-- A phone a push can go to. The phone names the row and sends the token Expo gave it. A token
-- belongs to one row: a phone that signs in as somebody else takes its token along.
CREATE TABLE push_device (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL,
    -- The auth session the phone was signed in with. A push only goes out while it is.
    session_id UUID        NOT NULL,
    token      TEXT        NOT NULL,
    -- IOS or ANDROID.
    platform   TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT push_device_token_key UNIQUE (token)
);

CREATE INDEX push_device_user_idx ON push_device (user_id);

-- A push Expo took in. Expo says a while later whether it reached Apple or Google: the receipt.
-- The row is kept until that was asked, and tells which phone to forget when the answer is that
-- the phone is no longer registered.
CREATE TABLE push_ticket (
    id         UUID        PRIMARY KEY,
    device_id  UUID        NOT NULL REFERENCES push_device (id) ON DELETE CASCADE,
    -- The id Expo gave the push, to ask for its receipt with.
    receipt_id TEXT        NOT NULL,
    sent_at    TIMESTAMPTZ NOT NULL
);

CREATE INDEX push_ticket_sent_idx ON push_ticket (sent_at);

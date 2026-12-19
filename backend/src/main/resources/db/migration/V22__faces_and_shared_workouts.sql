-- What a player is shown by, and what a shared session says (docs/decisions/0039 and 0040).

-- The drawn avatar the player chose, by its name in the app. NULL while they have chosen none: the
-- app then picks one by the account's id, the same one on every phone.
ALTER TABLE app_user ADD COLUMN avatar TEXT;

-- The picture a player is shown by in place of the avatar, one at most. It is small (the backend
-- scales it down and writes it anew, which drops where and when it was taken), so it is kept here
-- with the account and goes with it.
CREATE TABLE profile_picture (
    -- Also the picture's public address, so it is made at random and not in order of time.
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    -- A square JPEG.
    image      BYTEA       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT profile_picture_user_key UNIQUE (user_id)
);

-- A shared session in numbers, for the app to lay out. NULL for a post of another kind, and for one
-- from before this column: what that one says is in its lines, which every post still has.
ALTER TABLE feed_post ADD COLUMN workout JSONB;

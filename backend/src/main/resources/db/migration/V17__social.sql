-- Social: who follows whom, who may see whom, the feed with its reactions and comments, and what
-- players report about each other.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. Social erases a
-- user's rows when it hears that the account was purged. workout_id, subject_id and the ids of
-- boards and submissions belong to training, quests and records, kept without a foreign key for
-- the same reason.
--
-- docs/decisions/0027 and 0028 have the reasoning.

-- What a player has said about who may see them. No row means a public account.
CREATE TABLE social_player (
    -- The user's id.
    id              UUID        PRIMARY KEY,
    -- A private account is only seen by the followers its owner let in.
    private_account BOOLEAN     NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL
);

-- One player follows another. Following is one-way. A follow of a private account starts as a
-- request that its owner accepts or turns down; turned down, the row is gone.
CREATE TABLE social_follow (
    id          UUID        PRIMARY KEY,
    follower_id UUID        NOT NULL,
    followee_id UUID        NOT NULL,
    -- REQUESTED: waits for the followee. FOLLOWING: in place.
    status      TEXT        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    -- When it came into place: at once for a public account, on acceptance for a private one.
    followed_at TIMESTAMPTZ,
    CONSTRAINT social_follow_pair_key UNIQUE (follower_id, followee_id),
    CONSTRAINT social_follow_not_self CHECK (follower_id <> followee_id)
);

CREATE INDEX social_follow_followee_idx ON social_follow (followee_id, status);

-- One player has blocked another. Neither sees the other from then on, in either direction.
CREATE TABLE social_block (
    id         UUID        PRIMARY KEY,
    blocker_id UUID        NOT NULL,
    blocked_id UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT social_block_pair_key UNIQUE (blocker_id, blocked_id),
    CONSTRAINT social_block_not_self CHECK (blocker_id <> blocked_id)
);

CREATE INDEX social_block_blocked_idx ON social_block (blocked_id);

-- A post on the feed. The backend names it (UUIDv7), so the newest post has the highest id and
-- the feed is read by id. What it says is written when it is made, in sentences, because the
-- thing it is about belongs to another module.
CREATE TABLE feed_post (
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL,
    -- WORKOUT: a session its player shared. LEVEL: a level or a rank reached. REWARD: a badge tier,
    -- a step of the journey or a skill quest. RECORD: personal records a workout set.
    -- LEADERBOARD: a set a reviewer accepted onto a leaderboard.
    kind        TEXT        NOT NULL,
    -- What the post is about: the workout, the reward, the submission, or for a level an id made
    -- of the player and the level. One post per kind and subject, so an event heard twice posts once.
    subject_id  UUID        NOT NULL,
    -- The workout the post rests on, when it rests on one. It goes from the feed with the workout.
    workout_id  UUID,
    occurred_at TIMESTAMPTZ NOT NULL,
    headline    TEXT        NOT NULL,
    -- More about it, a JSON array of sentences.
    lines       JSONB       NOT NULL,
    -- What the app links or draws by, where the kind has it.
    level       INTEGER,
    rank_id     TEXT,
    xp          BIGINT,
    board_id    TEXT,
    -- Since when it is off the feed, and who took it off: OWNER or REVIEWER. A post its owner
    -- took off can be shared again; one a reviewer took off cannot.
    removed_at  TIMESTAMPTZ,
    removed_by  TEXT,
    created_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT feed_post_subject_key UNIQUE (kind, subject_id)
);

CREATE INDEX feed_post_user_idx ON feed_post (user_id, id DESC);
CREATE INDEX feed_post_workout_idx ON feed_post (workout_id) WHERE workout_id IS NOT NULL;

-- Things that no longer hold: a workout that was deleted or whose XP a reviewer took back, a
-- reward that was withdrawn. A post about one of them is not shown. Whether a post is shown is
-- asked when the feed is read, so it does not matter which is heard of first, the thing or its end.
CREATE TABLE feed_withheld (
    -- The workout or the reward.
    subject_id UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL,
    -- DELETED and WITHDRAWN are for good. REVOKED ends when the sanction is lifted: the row goes.
    reason     TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

-- One player's reaction to a post. One per player and post; reacting again changes it.
CREATE TABLE feed_reaction (
    id         UUID        PRIMARY KEY,
    post_id    UUID        NOT NULL REFERENCES feed_post (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL,
    -- RESPECT, FIRE or STRONG.
    kind       TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT feed_reaction_player_key UNIQUE (post_id, user_id)
);

CREATE INDEX feed_reaction_user_idx ON feed_reaction (user_id);

-- A comment on a post. The phone names it.
CREATE TABLE feed_comment (
    id         UUID        PRIMARY KEY,
    post_id    UUID        NOT NULL REFERENCES feed_post (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL,
    body       TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    -- Since when it is gone, and who removed it: AUTHOR, POST_OWNER or REVIEWER.
    removed_at TIMESTAMPTZ,
    removed_by TEXT
);

CREATE INDEX feed_comment_post_idx ON feed_comment (post_id, created_at);
CREATE INDEX feed_comment_user_idx ON feed_comment (user_id, created_at);

-- What one player reported: a post, a comment, or another player. The phone names it. It waits in
-- moderation's review queue; the decision comes back as an event.
CREATE TABLE social_report (
    id               UUID        PRIMARY KEY,
    reporter_id      UUID        NOT NULL,
    -- POST, COMMENT or PLAYER.
    subject_kind     TEXT        NOT NULL,
    -- The post, the comment, or the player.
    subject_id       UUID        NOT NULL,
    -- Whose post or comment it is, or the player.
    reported_user_id UUID        NOT NULL,
    -- SPAM, HARASSMENT, CHEATING, INAPPROPRIATE or OTHER.
    reason           TEXT        NOT NULL,
    note             TEXT,
    -- OPEN, UPHELD or DISMISSED, or CLOSED when what was reported went away before anyone decided.
    status           TEXT        NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL,
    decided_at       TIMESTAMPTZ,
    -- A player reports a thing once.
    CONSTRAINT social_report_once_key UNIQUE (reporter_id, subject_kind, subject_id)
);

CREATE INDEX social_report_subject_idx ON social_report (subject_kind, subject_id);
CREATE INDEX social_report_reported_idx ON social_report (reported_user_id);

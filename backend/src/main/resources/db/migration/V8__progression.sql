-- Progression: the rules the game runs on, the XP ledger, and what the ledger adds up to.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. Progression erases
-- a user's rows when it hears that the account was purged.

-- The numbers of the game, one row per version: what a workout pays, what a level costs, where the
-- ranks begin. The newest version is the one in force. A change is a new row added by a migration;
-- a row is never edited, because ledger rows name the version that set their amount.
CREATE TABLE progression_rules (
    version    INTEGER     PRIMARY KEY,
    rules      JSONB       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- The ledger. XP only ever changes by a row being added here; rows are never updated or deleted
-- (except when an account is erased). A row is also the audit record of the change: whose XP, how
-- much, in which skill, for what, when, and under which rules.
CREATE TABLE xp_event (
    id            UUID        PRIMARY KEY,
    user_id       UUID        NOT NULL,
    -- AWARD pays XP. REVERSAL takes back what an award paid: its amount is negative.
    kind          TEXT        NOT NULL,
    -- What the XP was paid for. WORKOUT: source_id is the workout.
    source_type   TEXT        NOT NULL,
    source_id     UUID        NOT NULL,
    -- The skill the XP was earned in. NULL for XP that belongs to no skill and only counts
    -- towards the overall level.
    skill         TEXT,
    amount        BIGINT      NOT NULL,
    rules_version INTEGER     NOT NULL REFERENCES progression_rules (version),
    -- When the thing that paid happened (a workout: when it ended), and when the row was written.
    occurred_at   TIMESTAMPTZ NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL
);

-- One award and one reversal per source and skill. This is what makes paying safe to repeat: an
-- event that is handled twice finds its rows already there.
CREATE UNIQUE INDEX xp_event_source_key ON xp_event (source_type, source_id, kind, skill) NULLS NOT DISTINCT;
CREATE INDEX xp_event_user_id_idx ON xp_event (user_id, created_at);

-- What the ledger adds up to per player, kept so that it does not have to be added up on every
-- read. Levels are not stored: a level is worked out from the XP with the rules in force, so
-- changing the curve needs no rewrite.
CREATE TABLE player_progress (
    user_id    UUID        PRIMARY KEY,
    total_xp   BIGINT      NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE skill_progress (
    id      UUID   PRIMARY KEY,
    user_id UUID   NOT NULL,
    skill   TEXT   NOT NULL,
    xp      BIGINT NOT NULL,
    CONSTRAINT skill_progress_user_skill_key UNIQUE (user_id, skill)
);

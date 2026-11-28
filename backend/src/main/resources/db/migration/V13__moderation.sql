-- Moderation: one queue for everything a person has to decide, the sanctions above an XP hold, and
-- the appeal against each of them.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. Moderation erases
-- a user's rows when it hears that the account was purged.

-- One thing waiting for a reviewer, or decided by one. Other modules ask for a review with an event
-- and hear the decision the same way; this table is the queue and the record of who decided what.
CREATE TABLE review (
    id            UUID        PRIMARY KEY,
    -- HELD_XP: subject_id is the workout whose XP is held.
    -- APPEAL: subject_id is the sanction the player appeals against.
    kind          TEXT        NOT NULL,
    subject_id    UUID        NOT NULL,
    -- The player the review is about.
    user_id       UUID        NOT NULL,
    -- When the thing under review happened, if it happened at one moment (a workout: when it ended).
    occurred_at   TIMESTAMPTZ,
    -- What is to be decided, in a sentence, and what is known about it, in a few more. They are
    -- written by the module that asked and shown to the reviewer as they are.
    summary       TEXT        NOT NULL,
    notes         JSONB       NOT NULL,
    -- The video that goes with it, if any. It belongs to the media module.
    video_id      UUID,
    -- OPEN, APPROVED, REJECTED, or WITHDRAWN when the thing went away before anyone decided.
    status        TEXT        NOT NULL,
    opened_at     TIMESTAMPTZ NOT NULL,
    decided_by    UUID,
    decided_at    TIMESTAMPTZ,
    decision_note TEXT,
    -- A thing is reviewed once. This is also what makes asking twice harmless.
    CONSTRAINT review_subject_key UNIQUE (kind, subject_id)
);

CREATE INDEX review_open_idx ON review (opened_at) WHERE status = 'OPEN';
CREATE INDEX review_user_id_idx ON review (user_id);

-- What was done about a player, above holding XP. A sanction is never deleted: lifting it fills
-- in lifted_at. The player can appeal against each one once.
CREATE TABLE sanction (
    id                UUID        PRIMARY KEY,
    user_id           UUID        NOT NULL,
    -- XP_REVERSAL: the XP of one workout is taken back; workout_id says which.
    -- LEADERBOARD_EXCLUSION: the player is left out of everything that compares players.
    -- BAN: the account can do nothing but read its sanctions and appeal.
    kind              TEXT        NOT NULL,
    workout_id        UUID,
    -- Why, in words the player reads.
    reason            TEXT        NOT NULL,
    imposed_by        UUID        NOT NULL,
    imposed_at        TIMESTAMPTZ NOT NULL,
    lifted_by         UUID,
    lifted_at         TIMESTAMPTZ,
    lift_note         TEXT,
    -- The appeal: what the player wrote, and what a reviewer answered.
    appeal_text       TEXT,
    appealed_at       TIMESTAMPTZ,
    appeal_granted    BOOLEAN,
    appeal_answer     TEXT,
    appeal_decided_at TIMESTAMPTZ,
    CONSTRAINT sanction_workout_only_for_reversal CHECK ((kind = 'XP_REVERSAL') = (workout_id IS NOT NULL))
);

CREATE INDEX sanction_user_id_idx ON sanction (user_id, imposed_at);
-- The XP of a workout is taken back once, whether or not that was lifted again.
CREATE UNIQUE INDEX sanction_workout_key ON sanction (workout_id) WHERE workout_id IS NOT NULL;
-- A player is excluded once at a time, and banned once at a time.
CREATE UNIQUE INDEX sanction_active_key ON sanction (user_id, kind) WHERE workout_id IS NULL AND lifted_at IS NULL;

-- Identity: a banned account. It can still sign in, to read why and to appeal; every other request
-- is refused.
ALTER TABLE app_user ADD COLUMN banned_at TIMESTAMPTZ;

-- Integrity: a workout whose XP a reviewer took back has the status REVOKED. revoked_from keeps
-- the status it had, for the day the sanction is lifted. revocation_lifted_at says that day has
-- come; it also keeps a sanction that arrives after its own lifting from revoking anything.
ALTER TABLE workout_assessment ADD COLUMN revoked_from TEXT;
ALTER TABLE workout_assessment ADD COLUMN revocation_lifted_at TIMESTAMPTZ;

-- The ledger gets one more source, and no new column. RESTORATION pays back what a sanction took
-- from a workout, when the sanction is lifted; its source_id is the workout. The workout's own
-- rows stay as they are: its awards, and the reversals that took them back.

-- XP that is held today moves into the queue. Until now a hold was decided where it was kept.
INSERT INTO review (id, kind, subject_id, user_id, occurred_at, summary, notes, status, opened_at)
SELECT a.id,
       'HELD_XP',
       a.id,
       a.user_id,
       a.occurred_at,
       a.set_count || ' sets, ' || trim(to_char(a.volume_kg, 'FM999,999,990')) || ' kg in all.',
       coalesce(
               (SELECT jsonb_agg(f.message ORDER BY f.created_at, f.id) FROM integrity_flag f WHERE f.workout_id = a.id),
               '[]'::jsonb),
       'OPEN',
       a.assessed_at
FROM workout_assessment a
WHERE a.status = 'HELD' AND a.deleted_at IS NULL;

-- Integrity: what the backend makes of a finished workout before it is paid.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. Integrity erases
-- a user's rows when it hears that the account was purged. workout_id carries none either: the
-- workout belongs to training, and an assessment outlives a workout its player deleted.

-- The thresholds of the plausibility rules, one row per version, the newest in force. Like the
-- progression rules they are data: a change is a new row added by a migration, and a row is never
-- edited, because every assessment names the version it was made with.
CREATE TABLE integrity_rules (
    version    INTEGER     PRIMARY KEY,
    rules      JSONB       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- One row per finished workout: what the rules made of it. Its id is the workout's id.
CREATE TABLE workout_assessment (
    id            UUID          PRIMARY KEY,
    user_id       UUID          NOT NULL,
    -- CLEAR: nothing to say. FLAGGED: something was noted, and the workout was paid.
    -- HELD: its XP waits for a reviewer. APPROVED, REJECTED: what the reviewer decided.
    -- UNSEEN: the workout was deleted before it could be assessed; the row keeps it from being
    -- assessed after all.
    status        TEXT          NOT NULL,
    -- The worst flag of the workout: INFO, WARNING or SEVERE. NULL without flags.
    severity      TEXT,
    -- LIVE, AFTERWARDS or TOO_LATE: how the logging of the workout counts.
    logging       TEXT,
    -- When the workout counts as done: when the phone says it ended, but never later than the
    -- moment the backend heard of it.
    occurred_at   TIMESTAMPTZ,
    set_count     INTEGER       NOT NULL,
    volume_kg     NUMERIC(12,2) NOT NULL,
    rules_version INTEGER       NOT NULL REFERENCES integrity_rules (version),
    assessed_at   TIMESTAMPTZ   NOT NULL,
    -- Set when the player deleted the workout. The assessment stays: a flag does not go away by
    -- deleting what earned it.
    deleted_at    TIMESTAMPTZ,
    -- Who decided a hold, when, and what they wrote down.
    reviewed_by   UUID,
    reviewed_at   TIMESTAMPTZ,
    review_note   TEXT
);

CREATE INDEX workout_assessment_user_id_idx ON workout_assessment (user_id, occurred_at);
CREATE INDEX workout_assessment_held_idx ON workout_assessment (assessed_at) WHERE status = 'HELD';

-- What a plausibility rule noted about a workout, in a sentence the player and a reviewer can read.
CREATE TABLE integrity_flag (
    id         UUID        PRIMARY KEY,
    workout_id UUID        NOT NULL REFERENCES workout_assessment (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL,
    -- HURRIED, LATE, TOO_LATE, CLOCK_AHEAD, LOAD_JUMP, VOLUME_SPIKE
    rule       TEXT        NOT NULL,
    severity   TEXT        NOT NULL,
    message    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX integrity_flag_workout_id_idx ON integrity_flag (workout_id);

-- The player's own history, as far as the rules need it: the heaviest set of each exercise in
-- each workout, as the weight it works out at for a single rep. A player's baseline for an exercise
-- is the best of these over the last weeks. Rows of a deleted workout are removed, and rows of a
-- held or rejected one do not count, so a made-up number never becomes the baseline.
CREATE TABLE exercise_record (
    id          UUID         PRIMARY KEY,
    workout_id  UUID         NOT NULL REFERENCES workout_assessment (id) ON DELETE CASCADE,
    user_id     UUID         NOT NULL,
    exercise_id UUID         NOT NULL,
    best_load   NUMERIC(8,2) NOT NULL,
    occurred_at TIMESTAMPTZ  NOT NULL
);

CREATE INDEX exercise_record_baseline_idx ON exercise_record (user_id, exercise_id, occurred_at);
CREATE INDEX exercise_record_workout_id_idx ON exercise_record (workout_id);

-- The first rules. docs/decisions/0019 has the reasoning.
--
-- timing: a workout of minSets sets or more whose sets were logged less than minMedianGapSeconds
--   apart (the median gap) was typed in afterwards. One that reaches the backend more than
--   onTimeHours after it ended counts as logged afterwards too, and after lateDays as too late.
--   A phone clock may run clockToleranceMinutes ahead before it is noted.
-- baseline: a player's baseline for an exercise is their best set of the last windowDays, once
--   minWorkouts earlier workouts had the exercise. A set's weight is turned into the weight for a
--   single rep (Epley), counting at most maxRepsCounted reps.
-- loadJump: a set that works out above warnAbove times the baseline is flagged, above holdAbove
--   its workout is held; only when the difference is more than minJumpKg.
-- volumeSpike: a workout of minVolumeKg or more that lifts more than warnAbove times the player's
--   biggest workout of the window is flagged, once minWorkouts workouts are known.
-- trust: every player starts at start; each assessed workout moves the score by clean, warning,
--   held, approved or rejected, between 0 and 100. Below holdWarningsBelow a warning holds the XP.
INSERT INTO integrity_rules (version, rules) VALUES (1, $rules$
{
    "timing": {
        "minSets": 5, "minMedianGapSeconds": 20,
        "onTimeHours": 48, "lateDays": 7, "clockToleranceMinutes": 5
    },
    "baseline": {"windowDays": 84, "minWorkouts": 2, "maxRepsCounted": 12},
    "loadJump": {"warnAbove": 1.3, "holdAbove": 1.75, "minJumpKg": 20},
    "volumeSpike": {"minWorkouts": 5, "warnAbove": 3.0, "minVolumeKg": 5000},
    "trust": {
        "start": 50, "clean": 1, "warning": -5, "held": -15, "approved": 10, "rejected": -25,
        "holdWarningsBelow": 30
    }
}
$rules$);

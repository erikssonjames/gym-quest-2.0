-- Training: the exercise catalog, the workouts a player has planned, and the workouts they have done.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. Training erases a
-- user's rows when it hears that the account was purged.

-- The catalog is data: it is changed by a migration, never by an app release. An exercise that is no
-- longer offered is retired, not deleted, because old workouts still point at it.
CREATE TABLE exercise (
    id           UUID        PRIMARY KEY,
    -- A stable name for rules and quests to refer to. Never changes once published.
    slug         TEXT        NOT NULL,
    name         TEXT        NOT NULL,
    -- What a set of it records: WEIGHTS (weight and reps), BODYWEIGHT (reps), HOLD (seconds).
    kind         TEXT        NOT NULL,
    muscle_group TEXT        NOT NULL,
    equipment    TEXT        NOT NULL,
    retired_at   TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT exercise_slug_key UNIQUE (slug)
);

-- A planned workout: a named list of exercises. The id comes from the phone.
CREATE TABLE workout_plan (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL,
    name       TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX workout_plan_user_id_idx ON workout_plan (user_id);

CREATE TABLE workout_plan_exercise (
    plan_id        UUID    NOT NULL REFERENCES workout_plan (id) ON DELETE CASCADE,
    position       INTEGER NOT NULL,
    exercise_id    UUID    NOT NULL REFERENCES exercise (id),
    target_sets    INTEGER NOT NULL,
    target_reps    INTEGER,
    target_seconds INTEGER,
    PRIMARY KEY (plan_id, position)
);

-- A workout that was done, or is being done. The id comes from the phone, and so do started_at and
-- finished_at; created_at and updated_at are when the backend heard about it.
CREATE TABLE workout (
    id          UUID          PRIMARY KEY,
    user_id     UUID          NOT NULL,
    -- The plan it followed, if any. Not a foreign key: the plan can be deleted afterwards.
    plan_id     UUID,
    -- The plan's name when the workout started. NULL for a freestyle session.
    name        TEXT,
    started_at  TIMESTAMPTZ   NOT NULL,
    finished_at TIMESTAMPTZ,
    -- Totals of the sets below, kept here so the history list does not have to add them up.
    set_count   INTEGER       NOT NULL,
    volume_kg   NUMERIC(12,2) NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL
);

CREATE INDEX workout_history_idx ON workout (user_id, finished_at DESC, id DESC) WHERE finished_at IS NOT NULL;
CREATE INDEX workout_unfinished_idx ON workout (updated_at) WHERE finished_at IS NULL;

CREATE TABLE workout_set (
    id               UUID         PRIMARY KEY,
    workout_id       UUID         NOT NULL REFERENCES workout (id) ON DELETE CASCADE,
    position         INTEGER      NOT NULL,
    exercise_id      UUID         NOT NULL REFERENCES exercise (id),
    reps             INTEGER,
    weight_kg        NUMERIC(6,2),
    duration_seconds INTEGER,
    -- When the phone says the set was done, and when the backend first received it. Section 5
    -- (integrity) compares the two to tell live logging from typing a workout in afterwards.
    performed_at     TIMESTAMPTZ  NOT NULL,
    received_at      TIMESTAMPTZ  NOT NULL
);

CREATE INDEX workout_set_workout_id_idx ON workout_set (workout_id);

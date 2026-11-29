-- Records: what a player's best is in every exercise, and the leaderboards a best can be put on
-- once a reviewer has seen it on video.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. Records erases a
-- user's rows when it hears that the account was purged. exercise_id, workout_id and video_id are
-- ids of training's and media's rows, kept without a foreign key for the same reason.
--
-- docs/decisions/0026 has the reasoning.

-- The numbers records run on, one row per version, like progression_rules. The newest version is
-- in force. A change is a new row added by a migration.
-- backend/src/test/resources/records/rules.json holds the same rules; a test fails when they differ.
--
-- estimate.maxReps: a set of more reps than this gives no estimate of what its player could lift
--   once. The formula is only any good for short sets.
-- board.size: how many places of a leaderboard one answer lists.
CREATE TABLE record_rules (
    version    INTEGER     PRIMARY KEY,
    rules      JSONB       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO record_rules (version, rules) VALUES (1, $rules$
{
    "estimate": {"maxReps": 12},
    "board": {"size": 50}
}
$rules$);

-- What records know of a workout: one row per finished workout, with the best set of each of its
-- exercises by every measure. A personal record is never stored. It is the best of these rows
-- that count, worked out when it is asked for, so a workout that stops counting (deleted, its XP
-- taken back) takes its records with it.
CREATE TABLE record_workout (
    -- The workout's id.
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL,
    -- UNASSESSED: its sets are known, integrity has not said yet whether it counts.
    -- STANDING counts. HELD waits for a reviewer. REJECTED: the reviewer turned it down.
    -- REVOKED: a reviewer took its XP back. REINSTATED: that was lifted, and it counts again.
    -- DELETED: its player deleted it; also written for a deletion that arrives before the workout.
    status      TEXT        NOT NULL,
    -- LIVE, AFTERWARDS or TOO_LATE, as integrity says. A workout that was too late never counts.
    logging     TEXT,
    occurred_at TIMESTAMPTZ,
    -- NULL until training has told of the sets; integrity's word can arrive first.
    -- [{"exerciseId": "...", "exerciseName": "Bench Press", "kind": "WEIGHTS", "measure": "WEIGHT",
    --   "value": 100, "reps": 3, "weightKg": 100}]
    marks       JSONB,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX record_workout_user_idx ON record_workout (user_id, occurred_at);

-- A leaderboard: one exercise, ranked by one measure, with the standard a video has to meet to
-- get on it. Like a quest, a board is not edited once players are on it: a new standard is a new
-- board under a new id, and the old one is retired.
CREATE TABLE record_board (
    -- A name, not a number: 'bench-press'. The app refers to it.
    id          TEXT        PRIMARY KEY,
    exercise_id UUID        NOT NULL,
    -- What it ranks by: WEIGHT (the heaviest single lift), REPS (the most in one set) or SECONDS
    -- (the longest hold).
    measure     TEXT        NOT NULL,
    -- The order boards are listed in.
    position    INTEGER     NOT NULL,
    -- What the video has to show. The player reads it before recording, the reviewer while watching.
    standard    TEXT        NOT NULL,
    retired_at  TIMESTAMPTZ
);

-- One board per exercise at a time.
CREATE UNIQUE INDEX record_board_exercise_key ON record_board (exercise_id) WHERE retired_at IS NULL;

INSERT INTO record_board (id, exercise_id, measure, position, standard)
SELECT b.id, e.id, b.measure, b.position, b.standard
FROM (VALUES
    ('back-squat', 'WEIGHT', 1,
     'One repetition with the bar on the back. The crease of the hip drops below the top of the knee, and the lifter stands back up to straight knees and hips with no help. The plates on the bar can be counted in the video.'),
    ('bench-press', 'WEIGHT', 2,
     'One repetition. The bar comes down to the chest, stops there, and is pressed up until the elbows are straight. Head, shoulders and hips stay on the bench and the feet on the floor, and nobody else touches the bar. The plates on the bar can be counted in the video.'),
    ('deadlift', 'WEIGHT', 3,
     'One repetition from the floor. The lifter ends standing upright with knees and hips straight, without resting the bar on the thighs on the way up, and puts the bar down under control. Straps are fine. The plates on the bar can be counted in the video.'),
    ('overhead-press', 'WEIGHT', 4,
     'One repetition, standing. The bar starts at the shoulders and is pressed overhead until the elbows are straight, without bending the knees to drive it. The plates on the bar can be counted in the video.'),
    ('pull-up', 'REPS', 5,
     'One set in one take, hands over the bar. Every repetition starts from a hang with straight arms and ends with the chin above the bar. No swinging or kicking, and no letting go of the bar before the set is over.'),
    ('chin-up', 'REPS', 6,
     'One set in one take, palms towards the face. Every repetition starts from a hang with straight arms and ends with the chin above the bar. No swinging or kicking, and no letting go of the bar before the set is over.'),
    ('push-up', 'REPS', 7,
     'One set in one take, filmed from the side. The body stays in one straight line from head to heels. In every repetition the chest comes down to a fist above the floor and the elbows end straight. The knees never touch the floor, and there is no resting on it.'),
    ('dip', 'REPS', 8,
     'One set in one take, on parallel bars. In every repetition the shoulders drop below the elbows and the elbows end straight. No swinging, and the feet never touch down.'),
    ('plank', 'SECONDS', 9,
     'One take, filmed from the side. On forearms and toes, the body in one straight line: the hips neither sag nor rise. The time runs from getting into the position until a knee touches the floor or the line breaks.'),
    ('dead-hang', 'SECONDS', 10,
     'One take. Hanging from a bar by both hands with straight arms and the feet off the ground, without straps. The time runs until a hand leaves the bar or a foot touches down.'),
    ('l-sit', 'SECONDS', 11,
     'One take, filmed from the side. Held up on the hands, on the floor or on bars, with the legs together, straight, and level with the hips or higher. The time runs until the heels drop below the hips or touch down.'),
    ('handstand-hold', 'SECONDS', 12,
     'One take. On the hands with straight arms and nothing to lean on. Walking on the hands to keep the balance is allowed. The time runs until a foot touches the floor or a wall.')
) AS b (id, measure, position, standard)
JOIN exercise e ON e.slug = b.id;

-- A video handed in to put one set on a leaderboard. The phone names it. It waits in the review
-- queue; the reviewer's decision comes back as an event. What the set was is copied here, so the
-- board can be read without the workout.
CREATE TABLE record_submission (
    id            UUID         PRIMARY KEY,
    user_id       UUID         NOT NULL,
    board_id      TEXT         NOT NULL REFERENCES record_board (id),
    -- The workout the set is from. The entry stands for as long as that workout counts.
    workout_id    UUID         NOT NULL,
    video_id      UUID         NOT NULL,
    exercise_name TEXT         NOT NULL,
    -- What the board ranks it by: kilograms, reps or seconds, depending on the board.
    value         NUMERIC(8,2) NOT NULL,
    -- The set as it was logged.
    reps          INTEGER,
    weight_kg     NUMERIC(6,2),
    seconds       INTEGER,
    -- When the workout counted as done. Of two equal entries the earlier one ranks higher.
    achieved_at   TIMESTAMPTZ  NOT NULL,
    -- PENDING, APPROVED or REJECTED, or WITHDRAWN when its workout went away before anyone decided.
    status        TEXT         NOT NULL,
    -- What the reviewer wrote down, for the player to read.
    note          TEXT,
    created_at    TIMESTAMPTZ  NOT NULL,
    decided_at    TIMESTAMPTZ
);

-- One video at a time per board.
CREATE UNIQUE INDEX record_submission_pending_key ON record_submission (user_id, board_id) WHERE status = 'PENDING';
-- A video proves one thing.
CREATE UNIQUE INDEX record_submission_video_key ON record_submission (video_id);
CREATE INDEX record_submission_board_idx ON record_submission (board_id) WHERE status = 'APPROVED';
CREATE INDEX record_submission_user_idx ON record_submission (user_id, created_at);
CREATE INDEX record_submission_workout_idx ON record_submission (workout_id);

-- What a player has said about where they compete. Everybody is on the open boards; a player who
-- says so is on the women's boards as well. No row means OPEN.
CREATE TABLE record_player (
    -- The user's id.
    id         UUID        PRIMARY KEY,
    -- OPEN or WOMEN.
    division   TEXT        NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

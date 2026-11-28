-- XP that waits for a review, and a limit on what the workouts of one day pay.
--
-- The ledger gets two more kinds of row. Nothing changes for the rows that are there.
--   HOLD     sets XP aside until a reviewer has looked at the workout that earned it. Its amount is
--            what will be paid; it is not part of the player's totals.
--   RELEASE  pays what a hold set aside.
-- A REVERSAL now also closes a hold that was turned down, with an amount of 0.
-- The totals in player_progress and skill_progress are the sum of AWARD, RELEASE and REVERSAL rows.

-- What the day's limit took off a row: the row earned amount + limited_by and pays amount.
ALTER TABLE xp_event ADD COLUMN limited_by BIGINT NOT NULL DEFAULT 0;

-- The day's limit adds up what a player's workouts of one day earned.
CREATE INDEX xp_event_user_occurred_idx ON xp_event (user_id, occurred_at);

-- Version 2 of the rules. Curves, ranks and the XP of a set are as in version 1. New:
--
-- workout.effort: a set of an exercise with a weight pays in full from 60% of the player's own
--   baseline for that exercise (their best of the last twelve weeks, which integrity keeps), in
--   proportion below that, never less than a quarter. A set above the baseline pays no more than
--   one at it.
-- workout.afterwardsShare: a workout typed in afterwards, or received more than two days late,
--   keeps half.
-- day: the first 3,000 XP the workouts of one UTC day earn are paid in full, the next 3,000 at
--   half, and nothing beyond: a day pays 4,500 XP at most. Workouts only; XP from other sources
--   is outside the limit.
--
-- docs/decisions/0020 has the reasoning and what the balancing simulator printed.
-- backend/src/test/resources/progression/rules.json holds the same rules; a test fails when the
-- two differ.
INSERT INTO progression_rules (version, rules) VALUES (2, $rules$
{
    "overallCurve": {"base": 1400, "doublingLevels": 14, "divisor": 4},
    "skillCurve": {"base": 470, "doublingLevels": 14, "divisor": 4},
    "workout": {
        "setXp": 100, "fullReps": 6, "fullSeconds": 30, "minShare": 0.25,
        "effort": {"fullFrom": 0.6, "minShare": 0.25},
        "afterwardsShare": 0.5,
        "setsPerExercise": [{"sets": 6, "share": 1.0}, {"sets": 4, "share": 0.5}],
        "setsPerWorkout": [{"sets": 30, "share": 1.0}, {"sets": 15, "share": 0.5}]
    },
    "day": {"tiers": [{"xp": 3000, "share": 1.0}, {"xp": 3000, "share": 0.5}]},
    "ranks": [
        {"id": "novice", "name": "Novice", "level": 1},
        {"id": "bronze", "name": "Bronze", "level": 10},
        {"id": "iron", "name": "Iron", "level": 20},
        {"id": "steel", "name": "Steel", "level": 30},
        {"id": "silver", "name": "Silver", "level": 40},
        {"id": "gold", "name": "Gold", "level": 50},
        {"id": "platinum", "name": "Platinum", "level": 60},
        {"id": "diamond", "name": "Diamond", "level": 70},
        {"id": "master", "name": "Master", "level": 80},
        {"id": "champion", "name": "Champion", "level": 90},
        {"id": "legend", "name": "Legend", "level": 99}
    ]
}
$rules$);

-- The first rules of the game. They were chosen with the balancing simulator
-- (./gradlew simulateProgression); docs/decisions/0016 has the reasoning and what it printed.
--
-- overallCurve and skillCurve: what a level costs. With a doubling every 14 levels a player who
--   trains three or four times a week gets 5 levels from the first session, reaches level 50 after
--   three months and level 99 after three years; a skill reaches 99 about a year later.
-- workout: a set pays 100 XP from 6 reps or 30 seconds, never less than a quarter of that. The
--   first 6 sets of an exercise and the first 30 of a workout pay in full, the next 4 and 15 half,
--   further sets nothing.
-- ranks: named by the overall level they start at.
--
-- backend/src/test/resources/progression/rules.json holds the same rules for the simulator to
-- play; a test fails when the two differ. New rules are a new migration with the next version.
INSERT INTO progression_rules (version, rules) VALUES (1, $rules$
{
    "overallCurve": {"base": 1400, "doublingLevels": 14, "divisor": 4},
    "skillCurve": {"base": 470, "doublingLevels": 14, "divisor": 4},
    "workout": {
        "setXp": 100, "fullReps": 6, "fullSeconds": 30, "minShare": 0.25,
        "setsPerExercise": [{"sets": 6, "share": 1.0}, {"sets": 4, "share": 0.5}],
        "setsPerWorkout": [{"sets": 30, "share": 1.0}, {"sets": 15, "share": 0.5}]
    },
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

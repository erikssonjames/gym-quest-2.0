-- Which muscles an exercise trains, for the analysis of HeroWeight Plus (docs/decisions/0052).
--
-- Primary: what the exercise is done for. A set counts as one direct set for each of them.
-- Secondary: what clearly works along. A set counts as one indirect set for each of them, and
-- indirect sets are always shown apart from direct ones, never added to them.
--
-- Like the rest of the catalog this is data. Moving a muscle is a migration, and changes what past
-- workouts are shown as, because nothing worked out from it is stored.
ALTER TABLE exercise
    ADD COLUMN primary_muscles   TEXT[] NOT NULL DEFAULT '{}',
    ADD COLUMN secondary_muscles TEXT[] NOT NULL DEFAULT '{}';

UPDATE exercise
SET primary_muscles = map.direct::text[], secondary_muscles = map.indirect::text[]
FROM (VALUES
    ('bench-press', '{CHEST}', '{FRONT_DELTS,TRICEPS}'),
    ('incline-bench-press', '{CHEST}', '{FRONT_DELTS,TRICEPS}'),
    ('dumbbell-bench-press', '{CHEST}', '{FRONT_DELTS,TRICEPS}'),
    ('incline-dumbbell-press', '{CHEST}', '{FRONT_DELTS,TRICEPS}'),
    ('dumbbell-fly', '{CHEST}', '{FRONT_DELTS}'),
    ('cable-fly', '{CHEST}', '{FRONT_DELTS}'),
    ('chest-press-machine', '{CHEST}', '{FRONT_DELTS,TRICEPS}'),
    ('push-up', '{CHEST}', '{FRONT_DELTS,TRICEPS,ABS}'),
    ('dip', '{CHEST,TRICEPS}', '{FRONT_DELTS}'),
    ('deadlift', '{GLUTES,HAMSTRINGS,LOWER_BACK}', '{QUADS,TRAPS,UPPER_BACK,LATS,FOREARMS}'),
    ('barbell-row', '{LATS,UPPER_BACK}', '{REAR_DELTS,BICEPS,FOREARMS,LOWER_BACK}'),
    ('dumbbell-row', '{LATS,UPPER_BACK}', '{REAR_DELTS,BICEPS,FOREARMS}'),
    ('t-bar-row', '{LATS,UPPER_BACK}', '{REAR_DELTS,BICEPS,FOREARMS,LOWER_BACK}'),
    ('lat-pulldown', '{LATS}', '{UPPER_BACK,BICEPS,FOREARMS}'),
    ('seated-cable-row', '{LATS,UPPER_BACK}', '{REAR_DELTS,BICEPS,FOREARMS}'),
    ('face-pull', '{REAR_DELTS,UPPER_BACK}', '{TRAPS}'),
    ('pull-up', '{LATS}', '{UPPER_BACK,BICEPS,FOREARMS}'),
    ('chin-up', '{LATS,BICEPS}', '{UPPER_BACK,FOREARMS}'),
    ('inverted-row', '{LATS,UPPER_BACK}', '{REAR_DELTS,BICEPS,FOREARMS}'),
    ('back-extension', '{LOWER_BACK}', '{GLUTES,HAMSTRINGS}'),
    ('dead-hang', '{FOREARMS}', '{LATS}'),
    ('overhead-press', '{FRONT_DELTS}', '{SIDE_DELTS,TRICEPS,TRAPS}'),
    ('dumbbell-shoulder-press', '{FRONT_DELTS}', '{SIDE_DELTS,TRICEPS}'),
    ('arnold-press', '{FRONT_DELTS}', '{SIDE_DELTS,TRICEPS}'),
    ('lateral-raise', '{SIDE_DELTS}', '{TRAPS}'),
    ('front-raise', '{FRONT_DELTS}', '{SIDE_DELTS}'),
    ('reverse-fly', '{REAR_DELTS}', '{UPPER_BACK}'),
    ('upright-row', '{SIDE_DELTS,TRAPS}', '{FRONT_DELTS,BICEPS}'),
    ('shrug', '{TRAPS}', '{FOREARMS}'),
    ('pike-push-up', '{FRONT_DELTS}', '{SIDE_DELTS,TRICEPS}'),
    ('handstand-hold', '{FRONT_DELTS}', '{TRICEPS,TRAPS,ABS}'),
    ('barbell-curl', '{BICEPS}', '{FOREARMS}'),
    ('dumbbell-curl', '{BICEPS}', '{FOREARMS}'),
    ('hammer-curl', '{BICEPS,FOREARMS}', '{}'),
    ('preacher-curl', '{BICEPS}', '{FOREARMS}'),
    ('cable-curl', '{BICEPS}', '{FOREARMS}'),
    ('triceps-pushdown', '{TRICEPS}', '{}'),
    ('skull-crusher', '{TRICEPS}', '{}'),
    ('overhead-triceps-extension', '{TRICEPS}', '{}'),
    ('close-grip-bench-press', '{TRICEPS}', '{CHEST,FRONT_DELTS}'),
    ('bench-dip', '{TRICEPS}', '{CHEST,FRONT_DELTS}'),
    ('back-squat', '{QUADS,GLUTES}', '{ADDUCTORS,HAMSTRINGS,LOWER_BACK}'),
    ('front-squat', '{QUADS}', '{GLUTES,ADDUCTORS,UPPER_BACK,ABS}'),
    ('goblet-squat', '{QUADS}', '{GLUTES,ADDUCTORS,ABS}'),
    ('romanian-deadlift', '{HAMSTRINGS,GLUTES}', '{LOWER_BACK,FOREARMS}'),
    ('hip-thrust', '{GLUTES}', '{HAMSTRINGS,QUADS}'),
    ('leg-press', '{QUADS}', '{GLUTES,ADDUCTORS,HAMSTRINGS}'),
    ('leg-extension', '{QUADS}', '{}'),
    ('leg-curl', '{HAMSTRINGS}', '{CALVES}'),
    ('dumbbell-lunge', '{QUADS,GLUTES}', '{HAMSTRINGS,ADDUCTORS}'),
    ('bulgarian-split-squat', '{QUADS,GLUTES}', '{HAMSTRINGS,ADDUCTORS}'),
    ('standing-calf-raise', '{CALVES}', '{}'),
    ('bodyweight-squat', '{QUADS}', '{GLUTES,ADDUCTORS}'),
    ('walking-lunge', '{QUADS,GLUTES}', '{HAMSTRINGS,ADDUCTORS}'),
    ('pistol-squat', '{QUADS,GLUTES}', '{HAMSTRINGS,ADDUCTORS,ABS}'),
    ('glute-bridge', '{GLUTES}', '{HAMSTRINGS}'),
    ('wall-sit', '{QUADS}', '{GLUTES}'),
    ('plank', '{ABS}', '{OBLIQUES}'),
    ('side-plank', '{OBLIQUES}', '{ABS}'),
    ('hollow-hold', '{ABS}', '{OBLIQUES}'),
    ('l-sit', '{ABS}', '{QUADS,TRICEPS}'),
    ('crunch', '{ABS}', '{OBLIQUES}'),
    ('sit-up', '{ABS}', '{OBLIQUES}'),
    ('hanging-leg-raise', '{ABS}', '{OBLIQUES,FOREARMS}'),
    ('russian-twist', '{OBLIQUES}', '{ABS}'),
    ('ab-wheel-rollout', '{ABS}', '{OBLIQUES,LATS}'),
    ('cable-crunch', '{ABS}', '{OBLIQUES}'),
    ('kettlebell-swing', '{GLUTES,HAMSTRINGS}', '{LOWER_BACK,FOREARMS}'),
    ('clean-and-press', '{GLUTES,FRONT_DELTS}', '{QUADS,HAMSTRINGS,LOWER_BACK,TRAPS,SIDE_DELTS,TRICEPS}'),
    ('thruster', '{QUADS,FRONT_DELTS}', '{GLUTES,ADDUCTORS,SIDE_DELTS,TRICEPS}'),
    ('farmers-carry', '{FOREARMS,TRAPS}', '{OBLIQUES}'),
    ('burpee', '{CHEST,QUADS}', '{FRONT_DELTS,TRICEPS,GLUTES,ABS}')
) AS map (slug, direct, indirect)
WHERE exercise.slug = map.slug;

-- A new exercise has to say what it is done for, or its sets would be missing from the analysis.
ALTER TABLE exercise
    ALTER COLUMN primary_muscles DROP DEFAULT,
    ADD CONSTRAINT exercise_trains_something CHECK (cardinality(primary_muscles) > 0),
    ADD CONSTRAINT exercise_muscle_once CHECK (NOT primary_muscles && secondary_muscles);

-- The same record rules, with what the analysis runs on.
-- freeDays: how many days back the charts of an exercise go without HeroWeight Plus.
-- workingSetPercent: a set below this share of the session's heaviest set of the exercise is a warm-up.
-- trendSessions, trendDays: fewer sessions, or closer together, say nothing about a direction.
-- levelPercent: a change a month of less than this share of the average is no change.
-- plateauSessions, plateauDays: so many sessions over so many days without a new best is a plateau.
-- longestPeriodDays: the longest period that can be asked about.
INSERT INTO record_rules (version, rules) VALUES (2, $rules$
{
    "estimate": {"maxReps": 12},
    "board": {"size": 50},
    "analysis": {
        "freeDays": 90,
        "workingSetPercent": 60,
        "trendSessions": 4,
        "trendDays": 14,
        "levelPercent": 1,
        "plateauSessions": 4,
        "plateauDays": 21,
        "longestPeriodDays": 3660
    }
}
$rules$);

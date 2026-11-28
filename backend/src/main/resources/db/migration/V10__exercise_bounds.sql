-- Hard bounds: the most a single set of an exercise can be. A set beyond them is refused when it
-- is logged, on the phone and again here. They are set where nobody has ever been, well above the
-- records, because a refusal cannot be argued with; what is merely unlikely for one player is the
-- integrity module's business and is flagged, not refused.
--
-- max_weight_kg: the weight lifted, or for bodyweight exercises and holds the weight added.
-- max_reps:      for exercises counted in reps. NULL for holds.
-- max_seconds:   for holds. NULL for everything else.
--
-- Like the rest of the catalog these are data: a bound is changed by a migration.
ALTER TABLE exercise ADD COLUMN max_weight_kg NUMERIC(6,2);
ALTER TABLE exercise ADD COLUMN max_reps INTEGER;
ALTER TABLE exercise ADD COLUMN max_seconds INTEGER;

-- What the equipment allows.
UPDATE exercise
SET max_weight_kg = CASE
        WHEN kind <> 'WEIGHTS' THEN 250
        WHEN equipment = 'BARBELL' THEN 300
        WHEN equipment = 'DUMBBELL' THEN 150
        WHEN equipment = 'CABLE' THEN 250
        WHEN equipment = 'MACHINE' THEN 400
        ELSE 150
    END,
    max_reps = CASE kind WHEN 'WEIGHTS' THEN 200 WHEN 'BODYWEIGHT' THEN 500 END,
    max_seconds = CASE kind WHEN 'HOLD' THEN 3600 END;

-- The lifts that go heavier than their equipment's usual.
UPDATE exercise SET max_weight_kg = 450 WHERE slug IN ('bench-press', 'close-grip-bench-press', 'romanian-deadlift');
UPDATE exercise SET max_weight_kg = 350 WHERE slug IN ('incline-bench-press', 'barbell-row', 't-bar-row', 'leg-extension');
UPDATE exercise SET max_weight_kg = 550 WHERE slug = 'deadlift';
UPDATE exercise SET max_weight_kg = 600 WHERE slug IN ('back-squat', 'standing-calf-raise');
UPDATE exercise SET max_weight_kg = 400 WHERE slug = 'front-squat';
UPDATE exercise SET max_weight_kg = 800 WHERE slug = 'hip-thrust';
UPDATE exercise SET max_weight_kg = 1000 WHERE slug = 'leg-press';

-- And the ones that go lighter.
UPDATE exercise SET max_weight_kg = 250 WHERE slug IN ('overhead-press', 'clean-and-press', 'thruster');
UPDATE exercise SET max_weight_kg = 200 WHERE slug IN ('upright-row', 'skull-crusher', 'triceps-pushdown', 'cable-crunch');
UPDATE exercise SET max_weight_kg = 150 WHERE slug IN ('barbell-curl', 'preacher-curl', 'cable-curl', 'cable-fly', 'face-pull');
UPDATE exercise SET max_weight_kg = 100 WHERE slug IN ('dumbbell-curl', 'hammer-curl');
UPDATE exercise SET max_weight_kg = 80 WHERE slug IN ('lateral-raise', 'front-raise', 'reverse-fly', 'dumbbell-fly');

-- Bodyweight exercises nobody does five hundred of in one set.
UPDATE exercise SET max_reps = 200
WHERE slug IN ('pull-up', 'chin-up', 'dip', 'pistol-squat', 'hanging-leg-raise', 'ab-wheel-rollout', 'pike-push-up');

-- Holds: an hour, unless the hold is known to go on for longer, or cannot.
UPDATE exercise SET max_seconds = 14400 WHERE slug = 'plank';
UPDATE exercise SET max_seconds = 7200 WHERE slug = 'wall-sit';
UPDATE exercise SET max_seconds = 1800 WHERE slug IN ('dead-hang', 'handstand-hold', 'hollow-hold', 'farmers-carry');
UPDATE exercise SET max_seconds = 600 WHERE slug = 'l-sit';

ALTER TABLE exercise ALTER COLUMN max_weight_kg SET NOT NULL;
ALTER TABLE exercise ADD CONSTRAINT exercise_bounds_fit_kind
    CHECK ((kind = 'HOLD' AND max_seconds IS NOT NULL AND max_reps IS NULL)
        OR (kind <> 'HOLD' AND max_reps IS NOT NULL AND max_seconds IS NULL));

-- Every exercise belongs to one of the game's four skills: PUSH, PULL, LEGS or CORE. A set earns
-- its XP in the skill of its exercise. Like the rest of the catalog this is data: an exercise is
-- moved to another skill by a migration, and XP already earned stays where it was earned.
ALTER TABLE exercise ADD COLUMN skill TEXT;

-- Most follow from the muscle group.
UPDATE exercise
SET skill = CASE muscle_group
    WHEN 'CHEST' THEN 'PUSH'
    WHEN 'SHOULDERS' THEN 'PUSH'
    WHEN 'BACK' THEN 'PULL'
    WHEN 'LEGS' THEN 'LEGS'
    WHEN 'CORE' THEN 'CORE'
END;

-- Shoulder work that pulls.
UPDATE exercise SET skill = 'PULL' WHERE slug IN ('reverse-fly', 'upright-row', 'shrug');

-- Arms: curls pull, triceps work pushes.
UPDATE exercise SET skill = 'PULL'
WHERE slug IN ('barbell-curl', 'dumbbell-curl', 'hammer-curl', 'preacher-curl', 'cable-curl');
UPDATE exercise SET skill = 'PUSH'
WHERE slug IN ('triceps-pushdown', 'skull-crusher', 'overhead-triceps-extension', 'close-grip-bench-press', 'bench-dip');

-- Full-body exercises go to the skill that does most of the work.
UPDATE exercise SET skill = 'LEGS' WHERE slug IN ('kettlebell-swing', 'thruster', 'burpee');
UPDATE exercise SET skill = 'PUSH' WHERE slug = 'clean-and-press';
UPDATE exercise SET skill = 'PULL' WHERE slug = 'farmers-carry';

ALTER TABLE exercise ALTER COLUMN skill SET NOT NULL;

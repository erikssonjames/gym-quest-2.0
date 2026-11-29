-- Quests and badges: what the game asks of a player, what the player has done towards it, and
-- what it paid.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. Quests erases a
-- user's rows when it hears that the account was purged. exercise_id and video_id are ids of
-- training's and media's rows, kept without a foreign key for the same reason.
--
-- docs/decisions/0024 and 0025 have the reasoning.

-- The player's own time zone, as the phone names it ("Europe/Stockholm"). A day and a week of
-- quests begin at the player's own midnight. NULL until a phone has said: UTC until then.
ALTER TABLE app_user ADD COLUMN time_zone TEXT;

-- The numbers quests run on that belong to no single quest, one row per version, like
-- progression_rules. The newest version is in force. A change is a new row added by a migration.
-- backend/src/test/resources/quests/rules.json holds the same rules; a test fails when they differ.
--
-- streak.daysPerWeek: a week counts towards the streak when the player trained on this many days
--   of it. The streak is the number of such weeks in a row.
-- claim.days: a finished quest can still be claimed this many days after its day or week ended.
CREATE TABLE quest_rules (
    version    INTEGER     PRIMARY KEY,
    rules      JSONB       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO quest_rules (version, rules) VALUES (1, $rules$
{
    "streak": {"daysPerWeek": 1},
    "claim": {"days": 7}
}
$rules$);

-- A quest: what to do, in which stretch of time, and what it pays. What a quest asks and pays is
-- never edited, because claims were paid on it. New numbers are a new quest under a new id, and
-- the old one is retired.
CREATE TABLE quest (
    -- A name, not a number: 'daily-train'. Claims and the app refer to it.
    id           TEXT        PRIMARY KEY,
    -- DAILY and WEEKLY quests are drawn for a day or a week and count what was done in it.
    -- JOURNEY quests count everything the player ever did and are done once.
    -- SKILL quests are proven with a video that a reviewer accepts, and are done once.
    kind         TEXT        NOT NULL,
    -- DAILY and WEEKLY: which of the period's places the quest competes for. A period gets one
    -- quest per slot, so the slots are also how many quests a day and a week have. 1 is the easy one.
    slot         INTEGER,
    -- JOURNEY and SKILL: the order they are listed in.
    position     INTEGER,
    -- The quest that has to be claimed before this one shows up. This is what makes a quest line.
    requires     TEXT        REFERENCES quest (id),
    title        TEXT        NOT NULL,
    -- A sentence more. For a SKILL quest it is the standard: what the video has to show.
    detail       TEXT,
    -- What is counted: WORKOUTS, SETS, REPS, HOLD_SECONDS, TRAINING_DAYS, SKILLS_TRAINED or
    -- STREAK_WEEKS. NULL for a SKILL quest, which counts nothing.
    metric       TEXT,
    -- Only sets of this skill count, or of this exercise. NULL for no such limit.
    skill        TEXT,
    exercise_id  UUID,
    -- How much of the metric it takes.
    target       INTEGER,
    xp           INTEGER     NOT NULL,
    -- The skill the XP is paid in. NULL for XP that only counts towards the overall level.
    reward_skill TEXT,
    -- From when on the quest is no longer drawn or shown. Claims that were paid stay paid.
    retired_at   TIMESTAMPTZ,
    CONSTRAINT quest_counts_or_is_proven CHECK ((kind = 'SKILL') = (metric IS NULL AND target IS NULL)),
    CONSTRAINT quest_slot_for_periods CHECK ((kind IN ('DAILY', 'WEEKLY')) = (slot IS NOT NULL)),
    CONSTRAINT quest_position_for_the_rest CHECK ((kind IN ('JOURNEY', 'SKILL')) = (position IS NOT NULL)),
    CONSTRAINT quest_pays CHECK (xp > 0)
);

-- Which quests a day or a week has, the same for every player. Drawn once, when the period is
-- first asked about, and kept, so that adding a quest to the pool never changes a period that
-- somebody is already playing.
CREATE TABLE quest_rotation (
    kind         TEXT     NOT NULL,
    -- The day, or the Monday of the week.
    period_start DATE     NOT NULL,
    slot         INTEGER  NOT NULL,
    quest_id     TEXT     NOT NULL REFERENCES quest (id),
    PRIMARY KEY (kind, period_start, slot)
);

-- What quests know of a workout: one row per workout integrity assessed, with the sets it had,
-- added up per exercise. Progress is never stored. It is counted from these rows, so a workout
-- that stops counting (deleted, its XP taken back) takes its progress with it.
CREATE TABLE quest_activity (
    -- The workout's id.
    id          UUID        PRIMARY KEY,
    user_id     UUID        NOT NULL,
    -- STANDING counts. HELD waits for a reviewer. REJECTED: the reviewer turned it down.
    -- REVOKED: a reviewer took its XP back. REINSTATED: that was lifted, and it counts again.
    -- DELETED: its player deleted it; also written for a deletion that arrives before the workout.
    status      TEXT        NOT NULL,
    -- LIVE, AFTERWARDS or TOO_LATE, as integrity says. A workout that was too late never counts.
    logging     TEXT,
    occurred_at TIMESTAMPTZ,
    -- The player's own day the workout belongs to, by their time zone when it was heard of.
    day         DATE,
    -- [{"exerciseId": "...", "skill": "PUSH", "sets": 3, "reps": 24, "seconds": 0}]
    parts       JSONB       NOT NULL DEFAULT '[]',
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX quest_activity_user_idx ON quest_activity (user_id, day);

-- A reward the player collected for a quest. The id names the payout in the XP ledger. A claim
-- whose quest is no longer done, because a workout it counted went away, is withdrawn: the XP is
-- taken back and the quest is open again.
CREATE TABLE quest_claim (
    id           UUID        PRIMARY KEY,
    user_id      UUID        NOT NULL,
    quest_id     TEXT        NOT NULL REFERENCES quest (id),
    -- The day or the Monday the quest was drawn for. NULL for a quest that is done once.
    period_start DATE,
    xp           INTEGER     NOT NULL,
    claimed_at   TIMESTAMPTZ NOT NULL,
    withdrawn_at TIMESTAMPTZ
);

-- One standing claim per quest and period. This is what makes claiming safe to repeat.
CREATE UNIQUE INDEX quest_claim_standing_key ON quest_claim (user_id, quest_id, period_start)
    NULLS NOT DISTINCT WHERE withdrawn_at IS NULL;
CREATE INDEX quest_claim_user_idx ON quest_claim (user_id);

-- A video handed in for a SKILL quest. The phone names it. It waits in the review queue; the
-- reviewer's decision comes back as an event.
CREATE TABLE quest_submission (
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL,
    quest_id   TEXT        NOT NULL REFERENCES quest (id),
    video_id   UUID        NOT NULL,
    -- PENDING, APPROVED or REJECTED.
    status     TEXT        NOT NULL,
    -- What the reviewer wrote down, for the player to read.
    note       TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    decided_at TIMESTAMPTZ
);

-- One video at a time per quest, and none once one was accepted.
CREATE UNIQUE INDEX quest_submission_live_key ON quest_submission (user_id, quest_id)
    WHERE status IN ('PENDING', 'APPROVED');
-- A video proves one thing.
CREATE UNIQUE INDEX quest_submission_video_key ON quest_submission (video_id);
CREATE INDEX quest_submission_user_idx ON quest_submission (user_id, created_at);

-- A badge: something that is counted for as long as the player plays, with tiers along the way.
-- A tier pays by itself when it is reached. Like quests, badges and tiers are never edited.
CREATE TABLE badge (
    id           TEXT        PRIMARY KEY,
    position     INTEGER     NOT NULL,
    name         TEXT        NOT NULL,
    detail       TEXT        NOT NULL,
    metric       TEXT        NOT NULL,
    skill        TEXT,
    exercise_id  UUID,
    reward_skill TEXT,
    retired_at   TIMESTAMPTZ
);

CREATE TABLE badge_tier (
    badge_id TEXT    NOT NULL REFERENCES badge (id),
    tier     INTEGER NOT NULL,
    target   INTEGER NOT NULL,
    xp       INTEGER NOT NULL,
    PRIMARY KEY (badge_id, tier),
    CONSTRAINT badge_tier_pays CHECK (tier > 0 AND target > 0 AND xp > 0)
);

-- A tier a player reached. The id names the payout in the XP ledger. Withdrawn like a claim when
-- what was counted no longer reaches the tier.
CREATE TABLE badge_award (
    id           UUID        PRIMARY KEY,
    user_id      UUID        NOT NULL,
    badge_id     TEXT        NOT NULL,
    tier         INTEGER     NOT NULL,
    xp           INTEGER     NOT NULL,
    awarded_at   TIMESTAMPTZ NOT NULL,
    withdrawn_at TIMESTAMPTZ,
    FOREIGN KEY (badge_id, tier) REFERENCES badge_tier (badge_id, tier)
);

CREATE UNIQUE INDEX badge_award_standing_key ON badge_award (user_id, badge_id, tier) WHERE withdrawn_at IS NULL;
CREATE INDEX badge_award_user_idx ON badge_award (user_id);

-- The first quests. A full set pays 100 XP and a session of a regular player about 1,700
-- (docs/decisions/0016, 0020). A day's three quests pay 240 together and a week's three 800, so
-- somebody who trains three or four times a week earns about a fifth more with quests than without.

-- Today's quests: one per slot. Slot 1 is done by showing up, slot 3 takes a long session.
INSERT INTO quest (id, kind, slot, title, metric, skill, target, xp, reward_skill) VALUES
    ('daily-train',        'DAILY', 1, 'Train today',                       'WORKOUTS',       NULL,   1,   40, NULL),
    ('daily-sets-5',       'DAILY', 1, 'Complete 5 sets today',             'SETS',           NULL,   5,   40, NULL),
    ('daily-reps-30',      'DAILY', 1, 'Do 30 reps today',                  'REPS',           NULL,   30,  40, NULL),
    ('daily-sets-12',      'DAILY', 2, 'Complete 12 sets today',            'SETS',           NULL,   12,  80, NULL),
    ('daily-reps-100',     'DAILY', 2, 'Do 100 reps today',                 'REPS',           NULL,   100, 80, NULL),
    ('daily-skills-2',     'DAILY', 2, 'Train two skills today',            'SKILLS_TRAINED', NULL,   2,   80, NULL),
    ('daily-push-6',       'DAILY', 2, 'Complete 6 Push sets today',        'SETS',           'PUSH', 6,   80, 'PUSH'),
    ('daily-pull-6',       'DAILY', 2, 'Complete 6 Pull sets today',        'SETS',           'PULL', 6,   80, 'PULL'),
    ('daily-legs-6',       'DAILY', 2, 'Complete 6 Legs sets today',        'SETS',           'LEGS', 6,   80, 'LEGS'),
    ('daily-core-3',       'DAILY', 2, 'Complete 3 Core sets today',        'SETS',           'CORE', 3,   80, 'CORE'),
    ('daily-sets-20',      'DAILY', 3, 'Complete 20 sets today',            'SETS',           NULL,   20,  120, NULL),
    ('daily-reps-200',     'DAILY', 3, 'Do 200 reps today',                 'REPS',           NULL,   200, 120, NULL),
    ('daily-skills-3',     'DAILY', 3, 'Train three skills today',          'SKILLS_TRAINED', NULL,   3,   120, NULL),
    ('daily-push-10',      'DAILY', 3, 'Complete 10 Push sets today',       'SETS',           'PUSH', 10,  120, 'PUSH'),
    ('daily-pull-10',      'DAILY', 3, 'Complete 10 Pull sets today',       'SETS',           'PULL', 10,  120, 'PULL'),
    ('daily-legs-10',      'DAILY', 3, 'Complete 10 Legs sets today',       'SETS',           'LEGS', 10,  120, 'LEGS'),
    ('daily-hold-120',     'DAILY', 3, 'Hold for 2 minutes in all today',   'HOLD_SECONDS',   NULL,   120, 120, NULL);

-- This week's quests.
INSERT INTO quest (id, kind, slot, title, metric, skill, target, xp, reward_skill) VALUES
    ('weekly-days-2',      'WEEKLY', 1, 'Train on 2 days this week',           'TRAINING_DAYS',  NULL,   2,   150, NULL),
    ('weekly-sets-25',     'WEEKLY', 1, 'Complete 25 sets this week',          'SETS',           NULL,   25,  150, NULL),
    ('weekly-workouts-2',  'WEEKLY', 1, 'Finish 2 workouts this week',         'WORKOUTS',       NULL,   2,   150, NULL),
    ('weekly-days-3',      'WEEKLY', 2, 'Train on 3 days this week',           'TRAINING_DAYS',  NULL,   3,   250, NULL),
    ('weekly-sets-50',     'WEEKLY', 2, 'Complete 50 sets this week',          'SETS',           NULL,   50,  250, NULL),
    ('weekly-skills-4',    'WEEKLY', 2, 'Train all four skills this week',     'SKILLS_TRAINED', NULL,   4,   250, NULL),
    ('weekly-reps-400',    'WEEKLY', 2, 'Do 400 reps this week',               'REPS',           NULL,   400, 250, NULL),
    ('weekly-days-4',      'WEEKLY', 3, 'Train on 4 days this week',           'TRAINING_DAYS',  NULL,   4,   400, NULL),
    ('weekly-sets-80',     'WEEKLY', 3, 'Complete 80 sets this week',          'SETS',           NULL,   80,  400, NULL),
    ('weekly-push-20',     'WEEKLY', 3, 'Complete 20 Push sets this week',     'SETS',           'PUSH', 20,  400, 'PUSH'),
    ('weekly-pull-20',     'WEEKLY', 3, 'Complete 20 Pull sets this week',     'SETS',           'PULL', 20,  400, 'PULL'),
    ('weekly-legs-20',     'WEEKLY', 3, 'Complete 20 Legs sets this week',     'SETS',           'LEGS', 20,  400, 'LEGS'),
    ('weekly-core-12',     'WEEKLY', 3, 'Complete 12 Core sets this week',     'SETS',           'CORE', 12,  400, 'CORE');

-- The journey: one line, each step showing up when the one before was claimed.
INSERT INTO quest (id, kind, position, requires, title, metric, target, xp) VALUES
    ('journey-first-workout', 'JOURNEY', 1, NULL,                    'Finish your first workout',   'WORKOUTS',       1,   100),
    ('journey-days-3',        'JOURNEY', 2, 'journey-first-workout', 'Train on 3 different days',   'TRAINING_DAYS',  3,   200),
    ('journey-skills-4',      'JOURNEY', 3, 'journey-days-3',        'Train all four skills',       'SKILLS_TRAINED', 4,   200),
    ('journey-sets-100',      'JOURNEY', 4, 'journey-skills-4',      'Complete 100 sets',           'SETS',           100, 300),
    ('journey-days-10',       'JOURNEY', 5, 'journey-sets-100',      'Train on 10 different days',  'TRAINING_DAYS',  10,  400),
    ('journey-streak-4',      'JOURNEY', 6, 'journey-days-10',       'Keep a 4 week streak',        'STREAK_WEEKS',   4,   500),
    ('journey-days-25',       'JOURNEY', 7, 'journey-streak-4',      'Train on 25 different days',  'TRAINING_DAYS',  25,  750),
    ('journey-streak-12',     'JOURNEY', 8, 'journey-days-25',       'Keep a 12 week streak',       'STREAK_WEEKS',   12,  1500);

-- Skill quests: feats done with the body's own weight, proven with a video. Lifts measured in
-- kilograms are left to the global records of section 8, which need classes to be fair.
INSERT INTO quest (id, kind, position, requires, title, detail, xp, reward_skill) VALUES
    ('skill-pull-up-1',   'SKILL', 1, NULL,               'One strict pull-up',
     'One pull-up from a dead hang, arms straight at the bottom, chin over the bar at the top, without swinging. Film the whole rep.',
     500, 'PULL'),
    ('skill-pull-up-10',  'SKILL', 2, 'skill-pull-up-1',  '10 strict pull-ups',
     'Ten pull-ups in one set without letting go of the bar: arms straight at the bottom, chin over the bar at the top, without swinging. Film the whole set.',
     1500, 'PULL'),
    ('skill-muscle-up',   'SKILL', 3, 'skill-pull-up-10', 'A strict muscle-up',
     'One muscle-up on a bar or on rings, from a dead hang to straight arms above it, without a kip. Film the whole rep.',
     2500, 'PULL'),
    ('skill-push-up-20',  'SKILL', 4, NULL,               '20 push-ups',
     'Twenty push-ups in one set: body in a straight line, chest down to a fist above the floor, arms straight at the top. Film the whole set from the side.',
     500, 'PUSH'),
    ('skill-push-up-40',  'SKILL', 5, 'skill-push-up-20', '40 push-ups',
     'Forty push-ups in one set: body in a straight line, chest down to a fist above the floor, arms straight at the top. Film the whole set from the side.',
     1000, 'PUSH'),
    ('skill-handstand-30', 'SKILL', 6, 'skill-push-up-40', 'A 30 second handstand',
     'A handstand held for thirty seconds without a wall and without walking on the hands. Film it from the side with a clock or a timer in view.',
     2500, 'PUSH'),
    ('skill-pistol-squat', 'SKILL', 7, NULL,              'A pistol squat on each leg',
     'One squat on each leg, hip below the knee at the bottom, the other leg off the floor throughout, without holding on to anything. Film both from the side.',
     1500, 'LEGS'),
    ('skill-plank-120',   'SKILL', 8, NULL,               'A 2 minute plank',
     'A plank on the forearms held for two minutes, body in a straight line throughout. Film it from the side with a clock or a timer in view.',
     1000, 'CORE'),
    ('skill-l-sit-20',    'SKILL', 9, 'skill-plank-120',  'A 20 second L-sit',
     'An L-sit held for twenty seconds on the floor, on bars or on rings: legs straight and level, feet off the floor throughout. Film it from the side.',
     1500, 'CORE');

-- The first badges. They count sessions, sets, reps and weeks, never kilograms: a badge for the
-- weight on the bar would pay for typing in a bigger number (docs/decisions/0016).
INSERT INTO badge (id, position, name, detail, metric, skill, reward_skill) VALUES
    ('frequent-lifter',   1, 'Frequent Lifter',   'Workouts finished.',                  'WORKOUTS',     NULL,   NULL),
    ('consistent-lifter', 2, 'Consistent Lifter', 'Your longest streak, in weeks.',      'STREAK_WEEKS', NULL,   NULL),
    ('set-collector',     3, 'Set Collector',     'Sets completed.',                     'SETS',         NULL,   NULL),
    ('rep-machine',       4, 'Rep Machine',       'Reps done.',                          'REPS',         NULL,   NULL),
    ('push-specialist',   5, 'Push Specialist',   'Push sets completed.',                'SETS',         'PUSH', 'PUSH'),
    ('pull-specialist',   6, 'Pull Specialist',   'Pull sets completed.',                'SETS',         'PULL', 'PULL'),
    ('legs-specialist',   7, 'Legs Specialist',   'Legs sets completed.',                'SETS',         'LEGS', 'LEGS'),
    ('core-specialist',   8, 'Core Specialist',   'Core sets completed.',                'SETS',         'CORE', 'CORE');

INSERT INTO badge_tier (badge_id, tier, target, xp) VALUES
    ('frequent-lifter', 1, 5, 100), ('frequent-lifter', 2, 25, 250), ('frequent-lifter', 3, 50, 500),
    ('frequent-lifter', 4, 100, 1000), ('frequent-lifter', 5, 250, 2000), ('frequent-lifter', 6, 500, 3000),
    ('frequent-lifter', 7, 1000, 5000),
    ('consistent-lifter', 1, 2, 100), ('consistent-lifter', 2, 4, 250), ('consistent-lifter', 3, 8, 500),
    ('consistent-lifter', 4, 12, 1000), ('consistent-lifter', 5, 26, 2500), ('consistent-lifter', 6, 52, 5000),
    ('set-collector', 1, 100, 100), ('set-collector', 2, 500, 300), ('set-collector', 3, 1500, 750),
    ('set-collector', 4, 5000, 1500), ('set-collector', 5, 10000, 2500), ('set-collector', 6, 25000, 5000),
    ('rep-machine', 1, 1000, 100), ('rep-machine', 2, 5000, 300), ('rep-machine', 3, 15000, 750),
    ('rep-machine', 4, 50000, 1500), ('rep-machine', 5, 100000, 3000),
    ('push-specialist', 1, 100, 100), ('push-specialist', 2, 500, 300), ('push-specialist', 3, 1500, 750),
    ('push-specialist', 4, 5000, 1500),
    ('pull-specialist', 1, 100, 100), ('pull-specialist', 2, 500, 300), ('pull-specialist', 3, 1500, 750),
    ('pull-specialist', 4, 5000, 1500),
    ('legs-specialist', 1, 100, 100), ('legs-specialist', 2, 500, 300), ('legs-specialist', 3, 1500, 750),
    ('legs-specialist', 4, 5000, 1500),
    ('core-specialist', 1, 50, 100), ('core-specialist', 2, 250, 300), ('core-specialist', 3, 750, 750),
    ('core-specialist', 4, 2500, 1500);

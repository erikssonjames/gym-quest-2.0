-- Weekly reports: what a player's week came to, kept as it was worked out.
--
-- user_id columns carry no foreign key: app_user belongs to the identity module. The report module
-- erases a user's rows when it hears that the account was purged.
--
-- docs/decisions/0053 has the reasoning.

-- One week of one player. The row is made when the first session of the week is assessed, and waits
-- until the week is over. It is worked out again when something about that week, or a week before it,
-- changes afterwards: a deleted session, a decision of a reviewer, a session that arrives late.
CREATE TABLE weekly_report (
    -- Made by the backend (UUIDv7). It stays the same for as long as the week has a row.
    id         UUID        PRIMARY KEY,
    user_id    UUID        NOT NULL,
    -- The Monday the week begins with.
    week       DATE        NOT NULL,
    -- Where the player was when the week was closed, and the two moments it lies between: from the
    -- first up to but not including the second. Null until then, and never changed after. The week
    -- before ends where this one begins, also for a player who moved from one zone to another.
    time_zone  TEXT,
    starts_at  TIMESTAMPTZ,
    ends_at    TIMESTAMPTZ,
    -- What the week came to. Null before it was worked out, and when no session of it counts (any more).
    contents   JSONB,
    -- When to work it out, or to work it out again. Null when there is nothing to do.
    due_at     TIMESTAMPTZ,
    made_at    TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT weekly_report_week_key UNIQUE (user_id, week)
);

CREATE INDEX weekly_report_due_idx ON weekly_report (due_at) WHERE due_at IS NOT NULL;

-- A report can be pushed to the phone like the rest, and switched off like the rest. Whoever has
-- chosen already chose before there were reports, and hears of them until they say otherwise.
ALTER TABLE notification_settings ADD COLUMN reports BOOLEAN NOT NULL DEFAULT TRUE;

-- What a week is compared with. The rest is as it was in version 2.
INSERT INTO record_rules (version, rules) VALUES (3, $rules$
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
    },
    "week": {
        "averageWeeks": 4,
        "consistencyWeeks": 8,
        "listed": 3
    }
}
$rules$);

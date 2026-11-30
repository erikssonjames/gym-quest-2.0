-- Operations: what the service knows about its own running. Neither table is anybody's data:
-- both hold the latest state only, one row per name, and can be emptied without loss.
--
-- docs/decisions/0031 has the reasoning.

-- How each scheduled job last fared. A row is written by the job itself when it ends, so a job
-- that stopped running shows as a row that grows old. A job that runs every few seconds writes
-- its row once a minute at most.
CREATE TABLE job_run (
    job_name               TEXT        PRIMARY KEY,
    -- How often the job is meant to run. Twice this without a success counts as overdue.
    expected_every_seconds BIGINT      NOT NULL,
    last_started_at        TIMESTAMPTZ NOT NULL,
    last_succeeded_at      TIMESTAMPTZ,
    -- The last failure is kept after the job has recovered, to be read.
    last_failed_at         TIMESTAMPTZ,
    last_error             TEXT,
    last_duration_ms       BIGINT      NOT NULL,
    -- Failures since the last success. 0 while the job is well.
    consecutive_failures   INTEGER     NOT NULL DEFAULT 0
);

-- What each data health check last found. A check is a query for rows that should not exist:
-- XP that does not add up, a workout one module knows and the next never heard of, something
-- left of an erased account. A check reports. It never repairs.
CREATE TABLE data_check_result (
    check_name    TEXT        PRIMARY KEY,
    checked_at    TIMESTAMPTZ NOT NULL,
    -- How many rows the check found. 0 is what it should be.
    violations    BIGINT      NOT NULL,
    -- The first few of them, as sentences: a JSON array.
    examples      JSONB       NOT NULL DEFAULT '[]',
    -- Since when the check has found something without a clean run in between.
    failing_since TIMESTAMPTZ,
    -- Set when the check itself could not run (it took too long, its query is wrong). The
    -- violations are then the ones of the last run that worked.
    error         TEXT,
    duration_ms   BIGINT      NOT NULL
);

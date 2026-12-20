-- Workouts built with AI (docs/decisions/0048).

-- That a player agreed to their request and what they trained lately being sent to the AI. The id is
-- the account's. Without a row nothing is sent, and taking the agreement back removes it.
CREATE TABLE coach_consent (
    id        UUID        PRIMARY KEY,
    agreed_at TIMESTAMPTZ NOT NULL
);

-- One workout a player asked for. The tries are counted from these rows, so a row stays when its text
-- (request and proposal) is removed.
CREATE TABLE coach_draft (
    id            UUID        PRIMARY KEY,
    user_id       UUID        NOT NULL,
    -- Asked for as a member, or one of the free tries.
    as_member     BOOLEAN     NOT NULL,
    status        TEXT        NOT NULL CHECK (status IN ('WORKING', 'READY', 'FAILED')),
    problem       TEXT        CHECK (problem IN ('NO_ANSWER', 'DECLINED')),
    request       JSONB,
    proposal      JSONB,
    -- Which model answered and what it cost, in tokens.
    model         TEXT,
    input_tokens  BIGINT,
    output_tokens BIGINT,
    created_at    TIMESTAMPTZ NOT NULL,
    finished_at   TIMESTAMPTZ
);

CREATE INDEX coach_draft_user ON coach_draft (user_id, created_at);
CREATE INDEX coach_draft_created ON coach_draft (created_at);

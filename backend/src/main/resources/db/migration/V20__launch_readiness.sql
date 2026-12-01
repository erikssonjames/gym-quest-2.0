-- Launch readiness: who may have an account, what they agreed to, and the one thing about the
-- body a player may tell us (docs/decisions/0034 and 0035).

ALTER TABLE app_user
    -- When the person said how old they are and was old enough. The birth date itself is not kept.
    -- NULL for an account from before the question was asked: the app asks it before anything else.
    ADD COLUMN age_confirmed_at        TIMESTAMPTZ,
    -- The version of the terms the person agreed to, and when. The app asks again when it is not
    -- the version in force.
    ADD COLUMN terms_version           TEXT,
    ADD COLUMN terms_accepted_at       TIMESTAMPTZ,
    -- Optional, and only ever there together with the moment the player agreed to it being kept.
    -- Taking the agreement back removes both.
    ADD COLUMN bodyweight_kg           NUMERIC(4, 1),
    ADD COLUMN bodyweight_consented_at TIMESTAMPTZ,
    ADD COLUMN bodyweight_updated_at   TIMESTAMPTZ;

ALTER TABLE app_user
    ADD CONSTRAINT app_user_terms_have_a_date CHECK ((terms_version IS NULL) = (terms_accepted_at IS NULL)),
    ADD CONSTRAINT app_user_bodyweight_is_consented
        CHECK ((bodyweight_kg IS NULL) = (bodyweight_consented_at IS NULL)
               AND (bodyweight_kg IS NULL) = (bodyweight_updated_at IS NULL)),
    ADD CONSTRAINT app_user_bodyweight_is_a_persons CHECK (bodyweight_kg BETWEEN 30 AND 300);

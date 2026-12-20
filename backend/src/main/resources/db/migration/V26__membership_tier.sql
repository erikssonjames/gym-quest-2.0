-- HeroWeight Plus comes in three tiers (docs/decisions/0049).

-- Which one an admin gave. What was given before there were tiers was all of it, which is MAX. It is
-- the default too, for the version of the service that runs while this one starts.
ALTER TABLE membership
    ADD COLUMN granted_tier TEXT NOT NULL DEFAULT 'MAX' CHECK (granted_tier IN ('LITE', 'PLUS', 'MAX'));

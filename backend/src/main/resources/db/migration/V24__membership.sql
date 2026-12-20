-- HeroWeight Plus (docs/decisions/0046).

-- Until when an account has Plus. The id is the account's. An account that never had it has no row,
-- and the row of one whose Plus ended stays, so that the app can say when. Whether somebody is a
-- member right now is worked out from the date when it is asked, never stored.
CREATE TABLE membership (
    id            UUID        PRIMARY KEY,
    -- Plus given by an admin: until when, which admin, and when they did.
    granted_until TIMESTAMPTZ NOT NULL,
    granted_by    UUID        NOT NULL,
    granted_at    TIMESTAMPTZ NOT NULL
);

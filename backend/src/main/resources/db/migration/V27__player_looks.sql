-- Keep the last free choices when a level or membership unlock is lost.
ALTER TABLE app_user
    ADD COLUMN card_style TEXT,
    ADD COLUMN free_avatar TEXT,
    ADD COLUMN free_card_style TEXT;
UPDATE app_user SET free_avatar = avatar
WHERE avatar IN ('fox','bear','wolf','owl','lion','panda','frog','shark','bull','gorilla','cat','dragon');

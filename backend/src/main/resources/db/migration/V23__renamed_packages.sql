-- An event that waits for its listener is stored with the names of two Java classes: its own and the
-- listener's. The classes moved when the app got its new name, so an event stored before that is
-- pointed at where they are now. Without this it would never be handled.
-- This is the one place the old name is still written down (docs/decisions/0045).
UPDATE event_publication
SET listener_id = replace(listener_id, 'com.gymquest.', 'com.heroweight.'),
    event_type  = replace(event_type, 'com.gymquest.', 'com.heroweight.')
WHERE listener_id LIKE '%com.gymquest.%'
   OR event_type LIKE '%com.gymquest.%';

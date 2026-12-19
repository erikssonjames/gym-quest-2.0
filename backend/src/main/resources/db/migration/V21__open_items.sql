-- Step 12.1: what the sections before left open, where it needs the schema.

-- Whether a player's milestones post themselves to the feed: a rank, a round level, a badge's
-- tier, a quest done once, personal records, a place on a leaderboard. A session is shared by
-- hand either way. Everybody who was there before this column keeps what they had: they post.
ALTER TABLE social_player ADD COLUMN posts_milestones BOOLEAN NOT NULL DEFAULT TRUE;

-- The reviews that were decided, the latest first: what a reviewer looks back through.
CREATE INDEX review_decided_idx ON review (decided_at DESC, id DESC) WHERE decided_at IS NOT NULL;

-- The comments of a post are read a stretch at a time, the latest first.
CREATE INDEX feed_comment_page_idx ON feed_comment (post_id, created_at DESC, id DESC) WHERE removed_at IS NULL;

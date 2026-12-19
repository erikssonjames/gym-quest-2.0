package com.heroweight.social.feed;

/** Who took a post or a comment off the feed. */
public enum RemovedBy {
    /** Whoever posted it or wrote it. */
    OWNER,
    /** For a comment: the owner of the post it was written under. */
    POST_OWNER,
    /** A reviewer, who upheld a report about it. */
    REVIEWER
}

package com.heroweight.moderation.review;

/** Where a review stands. Only an open one can be decided, and a decision is final. */
public enum ReviewStatus {
    /** Waiting for a reviewer. */
    OPEN,
    APPROVED,
    REJECTED,
    /** The thing went away before anyone decided: its player deleted it, or its sanction was lifted. */
    WITHDRAWN
}

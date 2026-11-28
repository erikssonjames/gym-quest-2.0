package com.gymquest.integrity.assessment;

import java.util.Set;

/** Where a workout stands with the plausibility rules. */
public enum AssessmentStatus {
    /** Nothing to say about it. */
    CLEAR,
    /** Something was noted, and the workout was paid all the same. */
    FLAGGED,
    /** Its XP waits for a reviewer. */
    HELD,
    /** A reviewer let the held XP through. */
    APPROVED,
    /** A reviewer turned the held XP down. */
    REJECTED,
    /** The workout was deleted before it could be assessed. The row keeps it from being assessed after all. */
    UNSEEN;

    /**
     * The workouts that count as the player's own history. One that is held, or was turned down,
     * does not: a made-up number must not become the baseline the next one is compared with.
     */
    public static final Set<AssessmentStatus> COUNTED = Set.of(CLEAR, FLAGGED, APPROVED);
}

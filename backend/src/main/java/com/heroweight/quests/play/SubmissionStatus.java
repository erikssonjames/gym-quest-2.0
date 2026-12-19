package com.heroweight.quests.play;

/** Where a video handed in for a skill quest stands. */
public enum SubmissionStatus {
    /** It waits in the review queue. */
    PENDING,
    /** A reviewer accepted it: the quest is done. */
    APPROVED,
    /** A reviewer turned it down. The player can hand in another. */
    REJECTED
}

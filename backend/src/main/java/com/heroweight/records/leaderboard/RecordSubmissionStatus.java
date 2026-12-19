package com.heroweight.records.leaderboard;

/** Where a video handed in for a leaderboard stands. */
public enum RecordSubmissionStatus {
    /** It waits in the review queue. */
    PENDING,
    /** A reviewer accepted it: the set is on the board for as long as its workout counts. */
    APPROVED,
    /** A reviewer turned it down. The player can hand in another. */
    REJECTED,
    /** Its workout stopped counting before anyone decided. */
    WITHDRAWN
}

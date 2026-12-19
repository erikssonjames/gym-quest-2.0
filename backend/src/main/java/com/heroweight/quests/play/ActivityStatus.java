package com.heroweight.quests.play;

/** Where a workout stands, as far as quests are concerned. */
public enum ActivityStatus {
    /** It counts. */
    STANDING,
    /** Its XP is held for a reviewer. It does not count until they let it through. */
    HELD,
    /** The reviewer turned it down. It never counts. */
    REJECTED,
    /** A reviewer took its XP back as a sanction. It does not count while that stands. */
    REVOKED,
    /** The sanction was lifted. It counts again, and cannot be revoked a second time. */
    REINSTATED,
    /** Its player deleted it. It never counts again. */
    DELETED;

    boolean counts() {
        return this == STANDING || this == REINSTATED;
    }
}

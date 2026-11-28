package com.gymquest.moderation;

/** What a review is about. With the id of the thing itself it names the subject of a review. */
public enum ReviewKind {
    /** A workout whose XP the plausibility rules hold. The subject is the workout. */
    HELD_XP,
    /** A player's appeal against a sanction. The subject is the sanction. */
    APPEAL
}

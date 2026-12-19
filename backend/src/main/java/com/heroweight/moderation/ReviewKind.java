package com.heroweight.moderation;

/** What a review is about. With the id of the thing itself it names the subject of a review. */
public enum ReviewKind {
    /** A workout whose XP the plausibility rules hold. The subject is the workout. */
    HELD_XP,
    /** A player's appeal against a sanction. The subject is the sanction. */
    APPEAL,
    /** A video a player handed in to prove a skill quest. The subject is the submission. */
    QUEST_VIDEO,
    /** A video a player handed in to put a set on a leaderboard. The subject is the submission. */
    RECORD_VIDEO,
    /**
     * Something a player wrote or posted, or a player, that another player reported. The subject is
     * the post or the comment, or for a player the report itself. Approving upholds the report.
     */
    REPORT
}

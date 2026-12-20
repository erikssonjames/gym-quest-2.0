package com.heroweight.coach.draft;

public enum DraftStatus {
    /** The AI is at it. */
    WORKING,
    /** There is a proposal to look at. */
    READY,
    /** There is none, and the player is not charged a try for it. */
    FAILED
}

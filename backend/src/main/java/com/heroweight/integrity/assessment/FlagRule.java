package com.heroweight.integrity.assessment;

/** The plausibility rule that raised a flag. */
public enum FlagRule {
    /** The sets were logged faster than sets can be done. */
    HURRIED,
    /** The workout reached the backend long after it ended. */
    LATE,
    /** The workout reached the backend so long after it ended that it no longer pays. */
    TOO_LATE,
    /** The phone's clock was ahead of the backend's. */
    CLOCK_AHEAD,
    /** A set far above what the player has lifted before. */
    LOAD_JUMP,
    /** Far more weight moved than in any of the player's workouts before. */
    VOLUME_SPIKE
}

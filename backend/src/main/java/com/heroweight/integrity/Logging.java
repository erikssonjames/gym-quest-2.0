package com.heroweight.integrity;

/**
 * How the logging of a workout counts. Progression decides what each of these pays; integrity only
 * says which one a workout is.
 */
public enum Logging {
    /** Logged set by set while it was done, and received in good time. */
    LIVE,
    /** Typed in after the fact, or received late: it still counts, for less. */
    AFTERWARDS,
    /** Received so long after it ended that it no longer pays. */
    TOO_LATE
}

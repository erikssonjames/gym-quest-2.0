package com.heroweight.integrity.assessment;

/** How much a flag weighs, from the lightest up. */
public enum Severity {
    /** A note on how the workout was counted. It says nothing against the player. */
    INFO,
    /** Unusual. Paid all the same, unless the player's trust score is low. */
    WARNING,
    /** Not believable as it stands: the XP is held until someone has looked at it. */
    SEVERE
}

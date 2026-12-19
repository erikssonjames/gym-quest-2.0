package com.heroweight.progression.ledger;

/** What a row of the ledger does to a player's XP. */
public enum XpEventKind {
    /** Pays XP. */
    AWARD,
    /**
     * Sets XP aside until a reviewer has looked at what earned it. Its amount is what will be paid;
     * until then it is not part of the player's totals.
     */
    HOLD,
    /** Pays what a hold set aside, because a reviewer let it through. */
    RELEASE,
    /**
     * Takes back what was paid, or closes a source that was never paid: a deleted workout, a hold
     * that was turned down. Its amount is negative, or zero when there was nothing to take back.
     */
    REVERSAL
}

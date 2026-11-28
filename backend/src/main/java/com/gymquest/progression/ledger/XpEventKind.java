package com.gymquest.progression.ledger;

/** What a row of the ledger does to a player's XP. */
public enum XpEventKind {
    /** Pays XP. */
    AWARD,
    /** Takes back what an award paid. Its amount is negative. */
    REVERSAL
}

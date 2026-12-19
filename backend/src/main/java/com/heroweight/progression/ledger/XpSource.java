package com.heroweight.progression.ledger;

/** What XP was paid for. With the id of the thing itself it names the source of a ledger row. */
public enum XpSource {
    /** A finished workout. */
    WORKOUT,
    /**
     * XP given back to a workout: a reviewer had taken it back as a sanction, and the sanction was
     * lifted. The id is the workout's. The workout's own rows stay as they were, awards and
     * reversals both.
     */
    RESTORATION,
    /** A quest the player finished and claimed. The id is the claim's, as quests name it. */
    QUEST,
    /** A tier of a badge. The id is the award's, as quests name it. */
    BADGE
}

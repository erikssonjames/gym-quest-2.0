package com.heroweight.quests.catalog;

/** In which stretch of time a quest is played, and how it is done. */
public enum QuestKind {
    /** Drawn for one day, and counts what was done on it. */
    DAILY,
    /** Drawn for one week, Monday to Sunday, and counts what was done in it. */
    WEEKLY,
    /** Counts everything the player ever did. Done once. */
    JOURNEY,
    /** Counts nothing: it is proven with a video that a reviewer accepts. Done once. */
    SKILL;

    /** Whether the quest belongs to a day or a week, as opposed to being done once. */
    public boolean periodic() {
        return this == DAILY || this == WEEKLY;
    }
}

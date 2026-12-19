package com.heroweight.quests.catalog;

/**
 * What a quest or a badge counts. Every one of them is counted from the sets of assessed workouts.
 * None counts the weight on the bar: integrity does not pass it on, so that nothing pays for a
 * bigger number typed in.
 */
public enum Metric {
    /** Workouts with at least one set that counts. */
    WORKOUTS,
    SETS,
    REPS,
    /** Seconds held, over all holds. */
    HOLD_SECONDS,
    /** Different days, by the player's own calendar, with at least one set that counts. */
    TRAINING_DAYS,
    /** Different skills among the sets that count. */
    SKILLS_TRAINED,
    /** The longest run of weeks in a row that each had enough training days. */
    STREAK_WEEKS
}

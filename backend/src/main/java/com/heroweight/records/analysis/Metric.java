package com.heroweight.records.analysis;

/** What two periods are compared by. */
public enum Metric {
    /** How many workouts that count. */
    SESSIONS,
    SESSIONS_PER_WEEK,
    /** On how many days there was one. */
    TRAINING_DAYS,
    SETS,
    /** The weight of every set times its reps, in kilograms. */
    VOLUME,
    /** How long a session took, in minutes: the one in the middle, so that one left open changes nothing. */
    SESSION_MINUTES,
    /** The weight of an average rep of the working sets, in kilograms. */
    AVERAGE_WEIGHT,
    /** The heaviest set, in kilograms. For a bodyweight exercise: the most weight added. */
    HEAVIEST,
    /** The highest estimate of what could be lifted once, in kilograms. */
    ONE_REP_MAX,
    /** The most reps in one set. */
    MOST_REPS,
    /** The longest hold, in seconds. */
    LONGEST_HOLD
}

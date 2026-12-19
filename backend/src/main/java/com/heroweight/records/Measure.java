package com.heroweight.records;

/**
 * What a record is a record of. Which of them an exercise has depends on what one set of it
 * records: a lift has a weight and an estimate, a bodyweight exercise reps and the weight added,
 * a hold seconds.
 */
public enum Measure {
    /** The heaviest weight in one set of at least one rep. For a bodyweight exercise: the most weight added. */
    WEIGHT,
    /** What the best set says its player could lift once, worked out from its weight and reps. */
    ONE_REP_MAX,
    /** The most reps in one set of a bodyweight exercise. */
    REPS,
    /** The longest hold. */
    SECONDS
}

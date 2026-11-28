package com.gymquest.training.catalog;

/** What one set of an exercise records. */
public enum ExerciseKind {
    /** Weight and reps: a bench press. */
    WEIGHTS,
    /** Reps, with extra weight if any was added: a pull-up. */
    BODYWEIGHT,
    /** Seconds, with extra weight if any was added: a plank. */
    HOLD
}

package com.heroweight.integrity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A finished workout was looked at by the plausibility rules. This is what progression pays on: a
 * workout is never paid for being finished, only for having been assessed. Published once per
 * workout.
 *
 * @param occurredAt when the workout counts as done: when the phone says it ended, but never later
 *     than the moment the backend heard of it
 * @param held the XP must wait for a reviewer; {@link WorkoutReviewed} follows with the decision
 * @param sets in the order they were done
 */
public record WorkoutAssessed(
        UUID workoutId, UUID userId, Instant occurredAt, Logging logging, boolean held, List<AssessedSet> sets) {

    public WorkoutAssessed {
        sets = List.copyOf(sets);
    }
}

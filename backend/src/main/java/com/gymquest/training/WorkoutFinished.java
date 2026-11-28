package com.gymquest.training;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A workout was finished and its sets are final. Published once per workout, however often the
 * phone repeats the write. It carries the sets, so a listener needs nothing more from training and
 * still has them if the workout is deleted before the event is handled.
 *
 * @param finishedAt when the phone says the workout ended
 * @param sets in the order they were done
 */
public record WorkoutFinished(UUID workoutId, UUID userId, Instant finishedAt, List<LoggedSet> sets) {

    public WorkoutFinished {
        sets = List.copyOf(sets);
    }
}

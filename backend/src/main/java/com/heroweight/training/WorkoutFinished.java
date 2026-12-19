package com.heroweight.training;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A workout was finished and its sets are final. Published once per workout, however often the
 * phone repeats the write. It carries the sets, so a listener needs nothing more from training and
 * still has them if the workout is deleted before the event is handled.
 *
 * <p>The times of the workout and of its sets are the phone's word. {@code receivedAt} is the one
 * time the backend knows for itself.
 *
 * @param startedAt when the phone says the workout began
 * @param finishedAt when the phone says the workout ended
 * @param receivedAt when the backend was told that the workout was over
 * @param sets in the order they were done
 */
public record WorkoutFinished(
        UUID workoutId, UUID userId, Instant startedAt, Instant finishedAt, Instant receivedAt, List<LoggedSet> sets) {

    public WorkoutFinished {
        sets = List.copyOf(sets);
    }
}

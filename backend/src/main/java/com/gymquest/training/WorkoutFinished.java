package com.gymquest.training;

import java.time.Instant;
import java.util.UUID;

/**
 * A workout was finished and its sets are final. Published once per workout, however often the
 * phone repeats the write.
 *
 * @param finishedAt when the phone says the workout ended
 */
public record WorkoutFinished(UUID workoutId, UUID userId, Instant finishedAt) {}

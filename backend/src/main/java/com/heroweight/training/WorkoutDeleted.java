package com.heroweight.training;

import java.util.UUID;

/**
 * The player deleted a workout that was finished. Whatever it earned them is taken back by the
 * modules that paid it. Not published for a workout that never finished, nor when a whole account is
 * erased: that is {@code AccountPurged}.
 */
public record WorkoutDeleted(UUID workoutId, UUID userId) {}

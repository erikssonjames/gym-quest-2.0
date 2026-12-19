package com.heroweight.integrity;

import java.util.UUID;

/**
 * The sanction that took a workout's XP back was lifted, and the workout still stands. Progression
 * pays back what it reversed. Not published for a workout its player deleted in the meantime.
 */
public record WorkoutReinstated(UUID workoutId, UUID userId) {}

package com.heroweight.integrity;

import java.util.UUID;

/**
 * A reviewer took back the XP of a workout that had been paid. Progression reverses what it paid.
 * The workout itself stays in its player's history. {@link WorkoutReinstated} follows if the
 * sanction is lifted.
 */
public record WorkoutRevoked(UUID workoutId, UUID userId) {}

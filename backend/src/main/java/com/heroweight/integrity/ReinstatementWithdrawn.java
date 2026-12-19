package com.heroweight.integrity;

import java.util.UUID;

/**
 * A workout that had been revoked and reinstated was deleted by its player. What the reinstatement
 * gave back is taken back again; {@code WorkoutDeleted} only reaches what the workout was paid in
 * the first place. It can arrive before the {@link WorkoutReinstated} it undoes.
 */
public record ReinstatementWithdrawn(UUID workoutId, UUID userId) {}

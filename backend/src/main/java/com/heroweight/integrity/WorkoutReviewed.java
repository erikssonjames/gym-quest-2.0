package com.heroweight.integrity;

import java.util.UUID;

/**
 * A reviewer decided about a workout whose XP was held. Approved, the XP is paid after all;
 * otherwise it never is.
 */
public record WorkoutReviewed(UUID workoutId, UUID userId, boolean approved) {}

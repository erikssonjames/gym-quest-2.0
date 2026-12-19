package com.heroweight.moderation;

import java.util.UUID;

/**
 * A sanction no longer applies: a reviewer lifted it, or granted the player's appeal against it.
 * What it took is given back.
 *
 * @param workoutId the workout whose XP was taken back, for an {@link SanctionKind#XP_REVERSAL}; otherwise null
 */
public record SanctionLifted(UUID sanctionId, UUID userId, SanctionKind kind, UUID workoutId) {}

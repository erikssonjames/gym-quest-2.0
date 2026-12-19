package com.heroweight.moderation;

import java.util.UUID;

/**
 * A reviewer sanctioned a player. Modules that keep something the sanction touches act on it.
 *
 * @param workoutId the workout whose XP is taken back, for an {@link SanctionKind#XP_REVERSAL}; otherwise null
 */
public record SanctionImposed(UUID sanctionId, UUID userId, SanctionKind kind, UUID workoutId) {}

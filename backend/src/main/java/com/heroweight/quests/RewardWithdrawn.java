package com.heroweight.quests;

import java.util.UUID;

/**
 * A reward no longer stands: a workout it counted on was deleted, or a reviewer took that
 * workout's XP back, and without it the quest is not done or the tier not reached. Progression
 * takes back what it paid. This can arrive before the {@link RewardEarned} it undoes.
 */
public record RewardWithdrawn(UUID rewardId, RewardKind kind, UUID userId) {}

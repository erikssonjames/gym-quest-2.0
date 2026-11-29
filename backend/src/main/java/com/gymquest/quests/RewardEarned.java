package com.gymquest.quests;

import com.gymquest.training.Skill;
import java.time.Instant;
import java.util.UUID;

/**
 * A player earned the reward of a quest or of a badge's tier. Progression pays it. Published once
 * per reward; {@link RewardWithdrawn} follows if what earned it stops counting.
 *
 * @param rewardId names this payout: the claim of a quest, or the award of a tier
 * @param name what it was earned with, as the player reads it: the quest's title, or the badge and its tier
 * @param xp what it pays, as the quest or the tier says
 * @param skill the skill the XP is paid in, or null for XP that only counts towards the overall level
 * @param occurredAt when it was earned
 */
public record RewardEarned(
        UUID rewardId, RewardKind kind, UUID userId, String name, long xp, Skill skill, Instant occurredAt) {}

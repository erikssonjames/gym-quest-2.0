package com.heroweight.quests;

import com.heroweight.training.Skill;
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
 * @param once whether it can be earned only once: a badge's tier, a step of the journey, a skill
 *     quest. A quest of a day or a week comes round again, and is not.
 */
public record RewardEarned(
        UUID rewardId,
        RewardKind kind,
        UUID userId,
        String name,
        long xp,
        Skill skill,
        Instant occurredAt,
        boolean once) {}

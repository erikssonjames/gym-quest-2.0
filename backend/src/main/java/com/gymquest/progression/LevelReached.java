package com.gymquest.progression;

import java.util.UUID;

/**
 * A payout took a player's overall level up. If it crossed several levels at once, this is
 * published once, for the last of them.
 */
public record LevelReached(UUID userId, int level, long totalXp) {}

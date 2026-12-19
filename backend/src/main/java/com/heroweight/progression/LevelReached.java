package com.heroweight.progression;

import java.util.UUID;

/**
 * A payout took a player's overall level up. If it crossed several levels at once, this is
 * published once, for the last of them.
 *
 * @param from the level the player was at before the payout
 * @param rankId the rank the player is in at {@code level}
 * @param rankReached whether the payout took the player into that rank
 */
public record LevelReached(
        UUID userId, int from, int level, long totalXp, String rankId, String rankName, boolean rankReached) {}

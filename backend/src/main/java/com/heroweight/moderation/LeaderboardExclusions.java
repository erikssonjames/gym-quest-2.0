package com.heroweight.moderation;

import com.heroweight.moderation.sanction.Sanctions;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * What a module that compares players with each other may ask moderation: who is left out. A
 * leaderboard asks every time it is read, so a sanction takes a player off it at once and lifting
 * the sanction puts them back.
 */
@Service
public class LeaderboardExclusions {

    private final Sanctions sanctions;

    LeaderboardExclusions(Sanctions sanctions) {
        this.sanctions = sanctions;
    }

    /** The players who are left out right now: those excluded from leaderboards, and the banned. */
    public Set<UUID> all() {
        return sanctions.leftOutOfLeaderboards();
    }

    /** Whether this player is left out right now. */
    public boolean applyTo(UUID userId) {
        return all().contains(userId);
    }
}

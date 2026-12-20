package com.heroweight.membership.standing;

import com.heroweight.membership.Tier;
import java.time.Instant;

/**
 * How a player stands with Plus at one moment.
 *
 * @param shown whether the app shows this player that there is such a thing as Plus
 * @param active whether they have it
 * @param tier which one they have, or had; null for a player who never had it
 * @param until when it ends, or ended; null for a player who never had it
 */
public record Standing(boolean shown, boolean active, Tier tier, Instant until) {

    static Standing without(boolean enabled) {
        return new Standing(enabled, false, null, null);
    }

    static Standing at(Instant now, Tier tier, Instant until, boolean enabled) {
        boolean active = now.isBefore(until);
        return new Standing(enabled || active, active, tier, until);
    }
}

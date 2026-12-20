package com.heroweight.membership.standing;

import java.time.Instant;

/**
 * How a player stands with Plus at one moment.
 *
 * @param shown whether the app shows this player that there is such a thing as Plus
 * @param active whether they have it
 * @param until when it ends, or ended; null for a player who never had it
 */
public record Standing(boolean shown, boolean active, Instant until) {

    static Standing at(Instant now, Instant until, boolean enabled) {
        boolean active = until != null && now.isBefore(until);
        return new Standing(enabled || active, active, until);
    }
}

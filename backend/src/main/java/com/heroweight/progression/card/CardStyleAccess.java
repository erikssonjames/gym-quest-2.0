package com.heroweight.progression.card;

import com.heroweight.membership.Memberships;
import com.heroweight.membership.Tier;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Who may have a style on their level card: those with HeroWeight Plus from the middle tier up
 * ({@code docs/decisions/0049}). Whatever keeps or shows a style asks here each time, and nothing else
 * in this module names a tier.
 */
@Component
public class CardStyleAccess {

    private static final Tier FROM = Tier.PLUS;

    private final Memberships memberships;

    CardStyleAccess(Memberships memberships) {
        this.memberships = memberships;
    }

    /** Whether a style is shown for this player right now. For reading: a style that was chosen rests without it. */
    public boolean allows(UUID userId) {
        return memberships.has(userId, FROM);
    }

    /** Refuses a player who may not choose a style, with {@code membership_required} (402). */
    public void require(UUID userId) {
        memberships.require(userId, FROM);
    }
}

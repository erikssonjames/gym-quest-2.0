package com.heroweight.membership;

import com.heroweight.membership.standing.MembershipBook;
import com.heroweight.membership.standing.Standing;
import com.heroweight.platform.ApiException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Whether a player has HeroWeight Plus right now, and which tier, for the modules that have something only members
 * get. Ask every time, and never keep the answer: Plus ends by a date passing, which no event tells.
 */
@Service
public class Memberships {

    private final MembershipBook book;

    Memberships(MembershipBook book) {
        this.book = book;
    }

    /** Which tier a player has right now. Empty for somebody without Plus. */
    public Optional<Tier> tierOf(UUID userId) {
        return Optional.of(book.standingOf(userId)).filter(Standing::active).map(Standing::tier);
    }

    /** Whether a player has Plus at all, whichever tier. */
    public boolean isMember(UUID userId) {
        return book.standingOf(userId).active();
    }

    /** Whether a player has this tier right now, or a larger one. */
    public boolean has(UUID userId, Tier least) {
        return tierOf(userId).filter(tier -> tier.compareTo(least) >= 0).isPresent();
    }

    /** Whether a player is shown that there is such a thing as Plus, and so what it has to offer. */
    public boolean isShownTo(UUID userId) {
        return book.standingOf(userId).shown();
    }

    /** Lets a member of any tier through and refuses anybody else, in a way the app answers by showing Plus. */
    public void require(UUID userId) {
        require(userId, Tier.LITE);
    }

    /** Lets a member of this tier or a larger one through, and refuses anybody else in the same way. */
    public void require(UUID userId, Tier least) {
        if (!has(userId, least)) {
            throw new ApiException(
                    HttpStatus.PAYMENT_REQUIRED, "membership_required", "This is a part of HeroWeight Plus.");
        }
    }
}

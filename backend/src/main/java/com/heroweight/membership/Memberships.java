package com.heroweight.membership;

import com.heroweight.membership.standing.MembershipBook;
import com.heroweight.membership.standing.Standing;
import com.heroweight.platform.ApiException;
import java.util.Collection;
import java.util.Map;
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

    public Map<UUID, Tier> activeTiers(Collection<UUID> ids) {
        return book.activeTiers(ids);
    }

    /** Whether a player has Plus at all, whichever tier. */
    public boolean isMember(UUID userId) {
        return book.standingOf(userId).active();
    }

    /** Whether a player is shown that there is such a thing as Plus, and so what it has to offer. */
    public boolean isShownTo(UUID userId) {
        return book.standingOf(userId).shown();
    }

    /** Lets a member of any tier through and refuses anybody else, in a way the app answers by showing Plus. */
    public void require(UUID userId) {
        if (!isMember(userId)) {
            throw new ApiException(
                    HttpStatus.PAYMENT_REQUIRED, "membership_required", "This is a part of HeroWeight Plus.");
        }
    }
}

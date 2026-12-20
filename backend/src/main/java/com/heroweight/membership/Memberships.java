package com.heroweight.membership;

import com.heroweight.membership.standing.MembershipBook;
import com.heroweight.platform.ApiException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Whether a player has HeroWeight Plus right now, for the modules that have something only members
 * get. Ask every time, and never keep the answer: Plus ends by a date passing, which no event tells.
 */
@Service
public class Memberships {

    private final MembershipBook book;

    Memberships(MembershipBook book) {
        this.book = book;
    }

    public boolean isMember(UUID userId) {
        return book.standingOf(userId).active();
    }

    /** Whether a player is shown that there is such a thing as Plus, and so what it has to offer. */
    public boolean isShownTo(UUID userId) {
        return book.standingOf(userId).shown();
    }

    /** Lets a member through and refuses anybody else, in a way the app answers by showing Plus. */
    public void require(UUID userId) {
        if (!isMember(userId)) {
            throw new ApiException(
                    HttpStatus.PAYMENT_REQUIRED, "membership_required", "This is a part of HeroWeight Plus.");
        }
    }
}

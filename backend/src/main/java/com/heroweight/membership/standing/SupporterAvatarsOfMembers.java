package com.heroweight.membership.standing;

import com.heroweight.identity.SupporterAvatars;
import com.heroweight.membership.Memberships;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Supporters are those with HeroWeight Plus, whichever tier. */
@Component
class SupporterAvatarsOfMembers implements SupporterAvatars {

    private final Memberships memberships;

    SupporterAvatarsOfMembers(Memberships memberships) {
        this.memberships = memberships;
    }

    @Override
    public void require(UUID userId) {
        memberships.require(userId);
    }
}

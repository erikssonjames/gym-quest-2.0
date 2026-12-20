package com.heroweight.membership.standing;

import com.heroweight.membership.Tier;
import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Which tier of Plus an account has, and until when. Its id is the user's id. */
@Entity
@Table(name = "membership")
class Membership extends AssignedIdEntity {

    @Enumerated(EnumType.STRING)
    private Tier grantedTier;

    private Instant grantedUntil;
    private UUID grantedBy;
    private Instant grantedAt;

    protected Membership() {}

    Membership(UUID userId) {
        super(userId);
    }

    /**
     * An admin gives this tier until then. It takes the place of what was given before, longer or
     * shorter. The moment is cut to what the database keeps, so that it reads the same afterwards.
     */
    void grant(Tier tier, Instant until, UUID admin, Instant now) {
        this.grantedTier = tier;
        this.grantedUntil = until.truncatedTo(ChronoUnit.MICROS);
        this.grantedBy = admin;
        this.grantedAt = now;
    }

    Tier tier() {
        return grantedTier;
    }

    Instant until() {
        return grantedUntil;
    }
}

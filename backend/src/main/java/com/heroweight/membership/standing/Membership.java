package com.heroweight.membership.standing;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Until when an account has Plus. Its id is the user's id. */
@Entity
@Table(name = "membership")
class Membership extends AssignedIdEntity {

    private Instant grantedUntil;
    private UUID grantedBy;
    private Instant grantedAt;

    protected Membership() {}

    Membership(UUID userId) {
        super(userId);
    }

    /**
     * An admin gives Plus until then. It takes the place of what was given before, longer or
     * shorter. The moment is cut to what the database keeps, so that it reads the same afterwards.
     */
    void grant(Instant until, UUID admin, Instant now) {
        this.grantedUntil = until.truncatedTo(ChronoUnit.MICROS);
        this.grantedBy = admin;
        this.grantedAt = now;
    }

    Instant until() {
        return grantedUntil;
    }
}

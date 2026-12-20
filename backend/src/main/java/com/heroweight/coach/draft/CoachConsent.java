package com.heroweight.coach.draft;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * That a player agreed to their request and what they trained lately being sent to the AI. Its id is
 * the user's id. Taking it back removes the row.
 */
@Entity
@Table(name = "coach_consent")
class CoachConsent extends AssignedIdEntity {

    private Instant agreedAt;

    protected CoachConsent() {}

    CoachConsent(UUID userId, Instant now) {
        super(userId);
        this.agreedAt = now;
    }
}

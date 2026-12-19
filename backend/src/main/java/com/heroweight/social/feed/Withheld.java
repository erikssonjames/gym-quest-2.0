package com.heroweight.social.feed;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A thing that no longer holds: a workout that was deleted or whose XP a reviewer took back or
 * turned down, a reward that was withdrawn. Its id is the id of that thing. Posts about it are not
 * shown for as long as the row is there.
 *
 * <p>Whether a post is shown is asked when the feed is read. So it does not matter whether the
 * feed hears first of the thing or of its end, and a workout that counts again (a sanction that
 * was lifted) brings its posts back by the row going away.
 */
@Entity
@Table(name = "feed_withheld")
@AttributeOverride(name = "id", column = @Column(name = "subject_id"))
public class Withheld extends AssignedIdEntity {

    /** Why a thing no longer holds. */
    public enum Reason {
        /** The workout was deleted. For good. */
        DELETED,
        /** A reviewer turned down the workout's held XP. For good. */
        REJECTED,
        /** A reviewer took the workout's XP back. Until the sanction is lifted. */
        REVOKED,
        /** The reward was withdrawn. For good. */
        WITHDRAWN
    }

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private Reason reason;

    private Instant createdAt;

    protected Withheld() {}

    public Withheld(UUID subjectId, UUID userId, Reason reason, Instant now) {
        super(subjectId);
        this.userId = userId;
        this.reason = reason;
        this.createdAt = now;
    }

    /** A workout that is deleted stays withheld, whatever it was withheld for before. */
    public void becomes(Reason reason) {
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}

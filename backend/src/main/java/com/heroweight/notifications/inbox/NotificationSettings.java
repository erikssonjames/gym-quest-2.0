package com.heroweight.notifications.inbox;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Which notifications a player wants pushed to their phone. Its id is the user's id. A player
 * without a row gets all of them. The list in the app holds every notification either way.
 */
@Entity
@Table(name = "notification_settings")
public class NotificationSettings extends AssignedIdEntity {

    private boolean follows;
    private boolean reactions;
    private boolean comments;
    private boolean rewards;
    private boolean reviews;
    private boolean reports;
    private Instant updatedAt;

    protected NotificationSettings() {}

    public NotificationSettings(UUID userId, Instant now) {
        super(userId);
        this.follows = true;
        this.reactions = true;
        this.comments = true;
        this.rewards = true;
        this.reviews = true;
        this.reports = true;
        this.updatedAt = now;
    }

    public void update(
            boolean follows,
            boolean reactions,
            boolean comments,
            boolean rewards,
            boolean reviews,
            boolean reports,
            Instant now) {
        this.follows = follows;
        this.reactions = reactions;
        this.comments = comments;
        this.rewards = rewards;
        this.reviews = reviews;
        this.reports = reports;
        this.updatedAt = now;
    }

    /** Whether notifications of this group are pushed. */
    public boolean pushes(NotificationKind.Group group) {
        return switch (group) {
            case FOLLOWS -> follows;
            case REACTIONS -> reactions;
            case COMMENTS -> comments;
            case REWARDS -> rewards;
            case REVIEWS -> reviews;
            case REPORTS -> reports;
        };
    }
}

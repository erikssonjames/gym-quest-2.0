package com.heroweight.notifications.inbox;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * One thing a player was told. What it says was written when it was made, in a sentence, because
 * the thing it is about belongs to another module. The backend names it (UUIDv7), so a newer one
 * has a higher id.
 */
@Entity
@Table(name = "notification")
public class Notification extends AssignedIdEntity {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private NotificationKind kind;

    private UUID actorId;
    private String text;

    @Enumerated(EnumType.STRING)
    private Target target;

    private UUID targetId;
    private String dedupeKey;
    private Instant createdAt;
    private Instant readAt;

    protected Notification() {}

    /**
     * @param actorId the player who did it, or null
     * @param targetId which post, player or session a tap leads to, or null
     * @param dedupeKey names the thing it is about; a player is told of one thing once
     */
    public Notification(
            UUID id,
            UUID userId,
            NotificationKind kind,
            UUID actorId,
            String text,
            Target target,
            UUID targetId,
            String dedupeKey,
            Instant now) {
        super(id);
        this.userId = userId;
        this.kind = kind;
        this.actorId = actorId;
        this.text = text;
        this.target = target;
        this.targetId = targetId;
        this.dedupeKey = dedupeKey;
        this.createdAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public NotificationKind getKind() {
        return kind;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getText() {
        return text;
    }

    public Target getTarget() {
        return target;
    }

    public UUID getTargetId() {
        return targetId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isRead() {
        return readAt != null;
    }
}

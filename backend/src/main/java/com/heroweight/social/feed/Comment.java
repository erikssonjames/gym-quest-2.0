package com.heroweight.social.feed;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A comment on a post. The phone names it, so sending it twice writes it once. A comment is not
 * edited: it can be removed, by whoever wrote it, by the owner of the post, or by a reviewer.
 */
@Entity
@Table(name = "feed_comment")
public class Comment extends AssignedIdEntity {

    private UUID postId;
    private UUID userId;
    private String body;
    private Instant createdAt;
    private Instant removedAt;

    @Enumerated(EnumType.STRING)
    private RemovedBy removedBy;

    protected Comment() {}

    public Comment(UUID id, UUID postId, UUID userId, String body, Instant now) {
        super(id);
        this.postId = postId;
        this.userId = userId;
        this.body = body;
        this.createdAt = now;
    }

    /** Returns whether it was there until now. */
    public boolean remove(RemovedBy by, Instant now) {
        if (removedAt != null) {
            return false;
        }
        this.removedAt = now;
        this.removedBy = by;
        return true;
    }

    public boolean isRemoved() {
        return removedAt != null;
    }

    public UUID getPostId() {
        return postId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

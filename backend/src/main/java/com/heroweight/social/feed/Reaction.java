package com.heroweight.social.feed;

import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.social.ReactionKind;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One player's reaction to a post. A player has one per post, and can change which it is. */
@Entity
@Table(name = "feed_reaction")
public class Reaction extends AssignedIdEntity {

    private UUID postId;
    private UUID userId;

    @Enumerated(EnumType.STRING)
    private ReactionKind kind;

    private Instant createdAt;

    protected Reaction() {}

    public Reaction(UUID id, UUID postId, UUID userId, ReactionKind kind, Instant now) {
        super(id);
        this.postId = postId;
        this.userId = userId;
        this.kind = kind;
        this.createdAt = now;
    }

    public void change(ReactionKind kind) {
        this.kind = kind;
    }

    public UUID getPostId() {
        return postId;
    }

    public UUID getUserId() {
        return userId;
    }

    public ReactionKind getKind() {
        return kind;
    }
}

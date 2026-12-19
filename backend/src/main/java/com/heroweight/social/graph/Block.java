package com.heroweight.social.graph;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * One player has blocked another. From then on neither sees the other: not the page, not the
 * posts, not the comments. Only the one who blocked can end it.
 */
@Entity
@Table(name = "social_block")
public class Block extends AssignedIdEntity {

    private UUID blockerId;
    private UUID blockedId;
    private Instant createdAt;

    protected Block() {}

    public Block(UUID id, UUID blockerId, UUID blockedId, Instant now) {
        super(id);
        this.blockerId = blockerId;
        this.blockedId = blockedId;
        this.createdAt = now;
    }

    public UUID getBlockerId() {
        return blockerId;
    }

    public UUID getBlockedId() {
        return blockedId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

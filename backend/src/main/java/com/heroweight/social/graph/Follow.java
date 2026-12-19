package com.heroweight.social.graph;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * One player follows another, or has asked to. Following is one-way: it says nothing about the
 * other direction. A follow of a private account waits as a request until its owner accepts it.
 */
@Entity
@Table(name = "social_follow")
public class Follow extends AssignedIdEntity {

    private UUID followerId;
    private UUID followeeId;

    @Enumerated(EnumType.STRING)
    private FollowStatus status;

    private Instant createdAt;
    private Instant followedAt;

    protected Follow() {}

    /** @param requested whether it has to wait for the followee, whose account is private */
    public Follow(UUID id, UUID followerId, UUID followeeId, boolean requested, Instant now) {
        super(id);
        this.followerId = followerId;
        this.followeeId = followeeId;
        this.status = requested ? FollowStatus.REQUESTED : FollowStatus.FOLLOWING;
        this.createdAt = now;
        this.followedAt = requested ? null : now;
    }

    /** The followee lets the follower in. Returns whether it was a request until now. */
    public boolean accept(Instant now) {
        if (status == FollowStatus.FOLLOWING) {
            return false;
        }
        status = FollowStatus.FOLLOWING;
        followedAt = now;
        return true;
    }

    public UUID getFollowerId() {
        return followerId;
    }

    public UUID getFolloweeId() {
        return followeeId;
    }

    public FollowStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

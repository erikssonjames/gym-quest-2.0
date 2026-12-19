package com.heroweight.social.graph;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * What a player has said about who may see them and what is posted for them. Its id is the user's
 * id. A player without a row has a public account, and their milestones post themselves.
 */
@Entity
@Table(name = "social_player")
public class SocialPlayer extends AssignedIdEntity {

    private boolean privateAccount;
    private boolean postsMilestones;
    private Instant updatedAt;

    protected SocialPlayer() {}

    public SocialPlayer(UUID userId, boolean privateAccount, Instant now) {
        super(userId);
        this.privateAccount = privateAccount;
        this.postsMilestones = true;
        this.updatedAt = now;
    }

    public void setPrivateAccount(boolean privateAccount, Instant now) {
        this.privateAccount = privateAccount;
        this.updatedAt = now;
    }

    public void setPostsMilestones(boolean postsMilestones, Instant now) {
        this.postsMilestones = postsMilestones;
        this.updatedAt = now;
    }

    public boolean isPrivateAccount() {
        return privateAccount;
    }

    /** Whether what the player reaches is posted to the feed by itself. */
    public boolean postsMilestones() {
        return postsMilestones;
    }
}

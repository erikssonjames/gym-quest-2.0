package com.heroweight.progression.ledger;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * What a player's ledger rows add up to. Its id is the user's id. It is only ever changed together
 * with the ledger row that explains the change.
 */
@Entity
@Table(name = "player_progress")
@AttributeOverride(name = "id", column = @Column(name = "user_id"))
public class PlayerProgress extends AssignedIdEntity {

    private long totalXp;
    private Instant updatedAt;

    protected PlayerProgress() {}

    public PlayerProgress(UUID userId, Instant now) {
        super(userId);
        this.updatedAt = now;
    }

    /** Follows a ledger row that was just written. */
    void add(long amount, Instant now) {
        totalXp += amount;
        updatedAt = now;
    }

    public long getTotalXp() {
        return totalXp;
    }
}

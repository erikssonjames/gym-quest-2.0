package com.heroweight.records.leaderboard;

import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.records.Division;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * What a player has said about where they compete. Its id is the user's id. A player without a
 * row is in the open division.
 */
@Entity
@Table(name = "record_player")
public class RecordPlayer extends AssignedIdEntity {

    @Enumerated(EnumType.STRING)
    private Division division;

    private Instant updatedAt;

    protected RecordPlayer() {}

    public RecordPlayer(UUID userId, Division division, Instant now) {
        super(userId);
        this.division = division;
        this.updatedAt = now;
    }

    public void compete(Division division, Instant now) {
        this.division = division;
        this.updatedAt = now;
    }

    public Division getDivision() {
        return division;
    }
}

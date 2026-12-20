package com.heroweight.quests.play;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The reward of a quest, collected by its player. The id names the payout in the XP ledger. A
 * claim is withdrawn when a workout it counted on stops counting and the quest is no longer done;
 * claiming again later is a new claim with a new id.
 */
@Entity
@Table(name = "quest_claim")
public class QuestClaim extends AssignedIdEntity {

    private UUID userId;
    private String questId;
    private LocalDate periodStart;
    private int xp;
    private Instant claimedAt;
    private Instant withdrawnAt;

    protected QuestClaim() {}

    /** @param periodStart the day or the Monday the quest was drawn for, or null for a quest that is done once */
    public QuestClaim(UUID id, UUID userId, String questId, LocalDate periodStart, int xp, Instant now) {
        super(id);
        this.userId = userId;
        this.questId = questId;
        this.periodStart = periodStart;
        this.xp = xp;
        this.claimedAt = now;
    }

    public void withdraw(Instant now) {
        this.withdrawnAt = now;
    }

    public String getQuestId() {
        return questId;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public int getXp() {
        return xp;
    }

    public Instant getClaimedAt() {
        return claimedAt;
    }
}

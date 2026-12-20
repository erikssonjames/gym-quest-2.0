package com.heroweight.quests.play;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A tier of a badge that a player reached. The id names the payout in the XP ledger. Like a
 * claim, it is withdrawn when what was counted no longer reaches the tier; reaching it again is a
 * new award.
 */
@Entity
@Table(name = "badge_award")
public class BadgeAward extends AssignedIdEntity {

    private UUID userId;
    private String badgeId;
    private int tier;
    private int xp;
    private Instant awardedAt;
    private Instant withdrawnAt;

    protected BadgeAward() {}

    public BadgeAward(UUID id, UUID userId, String badgeId, int tier, int xp, Instant now) {
        super(id);
        this.userId = userId;
        this.badgeId = badgeId;
        this.tier = tier;
        this.xp = xp;
        this.awardedAt = now;
    }

    public void withdraw(Instant now) {
        this.withdrawnAt = now;
    }

    public String getBadgeId() {
        return badgeId;
    }

    public int getTier() {
        return tier;
    }

    public int getXp() {
        return xp;
    }

    public Instant getAwardedAt() {
        return awardedAt;
    }
}

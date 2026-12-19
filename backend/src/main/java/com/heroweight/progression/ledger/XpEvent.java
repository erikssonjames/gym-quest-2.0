package com.heroweight.progression.ledger;

import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.training.Skill;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * One row of the XP ledger: XP paid to a player, held for them, or taken back. A row is written
 * once and never changed. There is at most one row of each kind per source and skill, which is what
 * lets the event that causes a payout arrive twice.
 */
@Entity
@Table(name = "xp_event")
public class XpEvent extends AssignedIdEntity {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private XpEventKind kind;

    @Enumerated(EnumType.STRING)
    private XpSource sourceType;

    private UUID sourceId;

    @Enumerated(EnumType.STRING)
    private Skill skill;

    private long amount;
    private long limitedBy;
    private int rulesVersion;
    private Instant occurredAt;
    private Instant createdAt;

    protected XpEvent() {}

    /**
     * @param skill the skill the XP belongs to, or null for XP that only counts towards the overall level
     * @param amount negative for a reversal
     * @param limitedBy what the day's limit took off the amount; the row earned this much more than it pays
     * @param rulesVersion the rules that set the amount
     * @param occurredAt when the thing that paid happened
     */
    public XpEvent(
            UUID id,
            UUID userId,
            XpEventKind kind,
            XpSource sourceType,
            UUID sourceId,
            Skill skill,
            long amount,
            long limitedBy,
            int rulesVersion,
            Instant occurredAt,
            Instant now) {
        super(id);
        this.userId = userId;
        this.kind = kind;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.skill = skill;
        this.amount = amount;
        this.limitedBy = limitedBy;
        this.rulesVersion = rulesVersion;
        this.occurredAt = occurredAt;
        this.createdAt = now;
    }

    public XpEventKind getKind() {
        return kind;
    }

    public UUID getSourceId() {
        return sourceId;
    }

    public Skill getSkill() {
        return skill;
    }

    public long getAmount() {
        return amount;
    }

    public long getLimitedBy() {
        return limitedBy;
    }

    public int getRulesVersion() {
        return rulesVersion;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}

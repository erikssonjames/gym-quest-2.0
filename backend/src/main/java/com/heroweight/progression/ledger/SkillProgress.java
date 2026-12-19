package com.heroweight.progression.ledger;

import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.training.Skill;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;

/** What a player's ledger rows add up to in one skill. One row per player and skill. */
@Entity
@Table(name = "skill_progress")
public class SkillProgress extends AssignedIdEntity {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private Skill skill;

    private long xp;

    protected SkillProgress() {}

    public SkillProgress(UUID id, UUID userId, Skill skill) {
        super(id);
        this.userId = userId;
        this.skill = skill;
    }

    /** Follows a ledger row that was just written. */
    void add(long amount) {
        xp += amount;
    }

    public Skill getSkill() {
        return skill;
    }

    public long getXp() {
        return xp;
    }
}

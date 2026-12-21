package com.heroweight.quests.catalog;

import com.heroweight.quests.Metric;
import com.heroweight.training.Skill;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A quest as a migration stored it: what to do, in which stretch of time, and what it pays. The
 * service only reads these rows. What a quest asks and pays never changes; new numbers are a new
 * quest.
 */
@Entity
@Table(name = "quest")
public class Quest {

    @Id
    private String id;

    @Enumerated(EnumType.STRING)
    private QuestKind kind;

    private Integer slot;
    private Integer position;
    private String requires;
    private String title;
    private String detail;

    @Enumerated(EnumType.STRING)
    private Metric metric;

    @Enumerated(EnumType.STRING)
    private Skill skill;

    private UUID exerciseId;
    private Integer target;
    private int xp;

    @Enumerated(EnumType.STRING)
    private Skill rewardSkill;

    private Instant retiredAt;

    protected Quest() {}

    /** A name, not a number: {@code daily-train}. */
    public String getId() {
        return id;
    }

    public QuestKind getKind() {
        return kind;
    }

    /** For a daily or weekly quest: which of the period's places it competes for. */
    public Integer getSlot() {
        return slot;
    }

    /** For a journey or skill quest: where it is listed. */
    public Integer getPosition() {
        return position;
    }

    /** The quest that has to be claimed before this one shows up, or null. */
    public String getRequires() {
        return requires;
    }

    public String getTitle() {
        return title;
    }

    /** A sentence more, or null. For a skill quest: what the video has to show. */
    public String getDetail() {
        return detail;
    }

    /** What is counted, or null for a skill quest. */
    public Metric getMetric() {
        return metric;
    }

    /** Only sets of this skill count, or null. */
    public Skill getSkill() {
        return skill;
    }

    /** Only sets of this exercise count, or null. */
    public UUID getExerciseId() {
        return exerciseId;
    }

    /** How much of the metric it takes. 1 for a skill quest: the one accepted video. */
    public int getTarget() {
        return target == null ? 1 : target;
    }

    public int getXp() {
        return xp;
    }

    /** The skill the XP is paid in, or null for XP that only counts towards the overall level. */
    public Skill getRewardSkill() {
        return rewardSkill;
    }

    /** Whether the quest is still drawn and shown at this moment. */
    public boolean isActive(Instant now) {
        return retiredAt == null || retiredAt.isAfter(now);
    }
}

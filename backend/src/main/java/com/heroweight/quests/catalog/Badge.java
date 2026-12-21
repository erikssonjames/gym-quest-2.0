package com.heroweight.quests.catalog;

import com.heroweight.quests.Metric;
import com.heroweight.training.Skill;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A badge as a migration stored it: something that is counted for as long as the player plays,
 * with tiers along the way. A tier pays by itself when it is reached. The service only reads
 * these rows.
 */
@Entity
@Table(name = "badge")
public class Badge {

    /**
     * One tier of a badge.
     *
     * @param tier counted from 1
     * @param target how much of the badge's metric the tier takes
     * @param xp what reaching it pays
     */
    @Embeddable
    public record Tier(int tier, int target, int xp) {}

    @Id
    private String id;

    private int position;
    private String name;
    private String detail;

    @Enumerated(EnumType.STRING)
    private Metric metric;

    @Enumerated(EnumType.STRING)
    private Skill skill;

    private UUID exerciseId;

    @Enumerated(EnumType.STRING)
    private Skill rewardSkill;

    private Instant retiredAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "badge_tier", joinColumns = @JoinColumn(name = "badge_id"))
    @OrderBy("tier")
    private List<Tier> tiers;

    protected Badge() {}

    /** A name, not a number: {@code frequent-lifter}. */
    public String getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public String getName() {
        return name;
    }

    /** What it counts, in a sentence. */
    public String getDetail() {
        return detail;
    }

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

    /** The skill the XP of its tiers is paid in, or null. */
    public Skill getRewardSkill() {
        return rewardSkill;
    }

    /** From the first tier up. */
    public List<Tier> getTiers() {
        return tiers;
    }

    public boolean isActive(Instant now) {
        return retiredAt == null || retiredAt.isAfter(now);
    }
}

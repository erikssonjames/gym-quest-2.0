package com.heroweight.training.catalog;

import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.training.Equipment;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.MuscleGroup;
import com.heroweight.training.Skill;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * One entry of the exercise catalog. Rows are written by migrations only: the service reads them.
 * A retired exercise can no longer be picked but still names the sets that were logged with it.
 * The three bounds are the most one set can be: beyond them a set is refused.
 */
@Entity
@Table(name = "exercise")
public class Exercise extends AssignedIdEntity {

    private String slug;
    private String name;

    @Enumerated(EnumType.STRING)
    private ExerciseKind kind;

    @Enumerated(EnumType.STRING)
    private MuscleGroup muscleGroup;

    @Enumerated(EnumType.STRING)
    private Skill skill;

    @Enumerated(EnumType.STRING)
    private Equipment equipment;

    private BigDecimal maxWeightKg;
    private Integer maxReps;
    private Integer maxSeconds;
    private Instant retiredAt;

    protected Exercise() {}

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }

    public ExerciseKind getKind() {
        return kind;
    }

    public MuscleGroup getMuscleGroup() {
        return muscleGroup;
    }

    public Skill getSkill() {
        return skill;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public BigDecimal getMaxWeightKg() {
        return maxWeightKg;
    }

    public Integer getMaxReps() {
        return maxReps;
    }

    public Integer getMaxSeconds() {
        return maxSeconds;
    }

    public boolean isRetired() {
        return retiredAt != null;
    }
}

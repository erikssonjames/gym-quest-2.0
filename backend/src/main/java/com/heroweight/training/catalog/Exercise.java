package com.heroweight.training.catalog;

import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.training.Equipment;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Muscle;
import com.heroweight.training.MuscleGroup;
import com.heroweight.training.Skill;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * One entry of the exercise catalog. Rows are written by migrations only: the service reads them.
 * A retired exercise can no longer be picked but still names the sets that were logged with it.
 * The three bounds are the most one set can be: beyond them a set is refused. Its muscles are names of
 * {@link Muscle}: the primary ones are what it is done for, the secondary ones work along.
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
    private String[] primaryMuscles;
    private String[] secondaryMuscles;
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

    public List<Muscle> getPrimaryMuscles() {
        return muscles(primaryMuscles);
    }

    public List<Muscle> getSecondaryMuscles() {
        return muscles(secondaryMuscles);
    }

    private static List<Muscle> muscles(String[] names) {
        return Arrays.stream(names).map(Muscle::valueOf).toList();
    }

    public boolean isRetired() {
        return retiredAt != null;
    }
}

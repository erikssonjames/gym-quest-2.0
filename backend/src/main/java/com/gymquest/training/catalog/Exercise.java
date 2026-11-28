package com.gymquest.training.catalog;

import com.gymquest.platform.AssignedIdEntity;
import com.gymquest.training.ExerciseKind;
import com.gymquest.training.Skill;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * One entry of the exercise catalog. Rows are written by migrations only: the service reads them.
 * A retired exercise can no longer be picked but still names the sets that were logged with it.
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

    public boolean isRetired() {
        return retiredAt != null;
    }
}

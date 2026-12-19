package com.heroweight.integrity.assessment;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * The heaviest set of one exercise in one workout, as the weight it works out at for a single rep.
 * A player's baseline for an exercise is the best of these over the last weeks.
 */
@Entity
@Table(name = "exercise_record")
public class ExerciseRecord extends AssignedIdEntity {

    private UUID workoutId;
    private UUID userId;
    private UUID exerciseId;
    private BigDecimal bestLoad;
    private Instant occurredAt;

    protected ExerciseRecord() {}

    public ExerciseRecord(UUID id, UUID workoutId, UUID userId, UUID exerciseId, BigDecimal bestLoad, Instant occurredAt) {
        super(id);
        this.workoutId = workoutId;
        this.userId = userId;
        this.exerciseId = exerciseId;
        this.bestLoad = bestLoad;
        this.occurredAt = occurredAt;
    }
}

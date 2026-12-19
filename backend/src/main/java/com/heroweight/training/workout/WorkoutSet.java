package com.heroweight.training.workout;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One set of one exercise in a workout. Which of reps, weight and duration it has depends on the
 * kind of exercise. {@code performedAt} is the phone's word for when it was done; {@code receivedAt}
 * is when the backend first heard of it and never changes afterwards.
 */
@Entity
@Table(name = "workout_set")
public class WorkoutSet extends AssignedIdEntity {

    private UUID workoutId;
    private int position;
    private UUID exerciseId;
    private Integer reps;
    private BigDecimal weightKg;
    private Integer durationSeconds;
    private Instant performedAt;
    private Instant receivedAt;

    protected WorkoutSet() {}

    public WorkoutSet(UUID id, UUID workoutId, Instant receivedAt) {
        super(id);
        this.workoutId = workoutId;
        this.receivedAt = receivedAt;
    }

    public void update(
            int position, UUID exerciseId, Integer reps, BigDecimal weightKg, Integer durationSeconds, Instant performedAt) {
        this.position = position;
        this.exerciseId = exerciseId;
        this.reps = reps;
        this.weightKg = weightKg;
        this.durationSeconds = durationSeconds;
        this.performedAt = performedAt;
    }

    public UUID getWorkoutId() {
        return workoutId;
    }

    public int getPosition() {
        return position;
    }

    public UUID getExerciseId() {
        return exerciseId;
    }

    public Integer getReps() {
        return reps;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public Instant getPerformedAt() {
        return performedAt;
    }
}

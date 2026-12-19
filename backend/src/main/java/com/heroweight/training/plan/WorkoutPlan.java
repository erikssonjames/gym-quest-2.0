package com.heroweight.training.plan;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A workout the player has planned: a name and an ordered list of exercises. Its id comes from the phone. */
@Entity
@Table(name = "workout_plan")
public class WorkoutPlan extends AssignedIdEntity {

    private UUID userId;
    private String name;

    @ElementCollection
    @CollectionTable(name = "workout_plan_exercise", joinColumns = @JoinColumn(name = "plan_id"))
    @OrderColumn(name = "position")
    private List<PlanExercise> exercises = new ArrayList<>();

    private Instant createdAt;
    private Instant updatedAt;

    protected WorkoutPlan() {}

    public WorkoutPlan(UUID id, UUID userId, Instant now) {
        super(id);
        this.userId = userId;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void replace(String name, List<PlanExercise> exercises, Instant now) {
        this.name = name;
        this.exercises.clear();
        this.exercises.addAll(exercises);
        this.updatedAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public List<PlanExercise> getExercises() {
        return List.copyOf(exercises);
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

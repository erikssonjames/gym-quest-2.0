package com.heroweight.training.plan;

import jakarta.persistence.Embeddable;
import java.util.UUID;

/**
 * One line of a planned workout: an exercise and what the player means to do of it. Reps are the
 * target for weights and bodyweight exercises, seconds for holds; either can be left open.
 */
@Embeddable
public record PlanExercise(UUID exerciseId, int targetSets, Integer targetReps, Integer targetSeconds) {}

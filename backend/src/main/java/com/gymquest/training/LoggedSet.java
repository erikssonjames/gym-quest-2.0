package com.gymquest.training;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One set of a finished workout, with what the catalog says about its exercise. Which of reps,
 * weight and duration it has depends on {@code kind}.
 *
 * @param weightKg the weight lifted, or for bodyweight exercises and holds the weight added, if any
 */
public record LoggedSet(
        UUID exerciseId, ExerciseKind kind, Skill skill, Integer reps, BigDecimal weightKg, Integer durationSeconds) {}

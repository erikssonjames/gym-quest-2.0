package com.heroweight.training;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One set of a finished workout, with what the catalog says about its exercise. Which of reps,
 * weight and duration it has depends on {@code kind}.
 *
 * @param exerciseName the name of the exercise when the workout was finished, for a sentence about the set
 * @param weightKg the weight lifted, or for bodyweight exercises and holds the weight added, if any
 * @param performedAt when the phone says the set was done
 */
public record LoggedSet(
        UUID exerciseId,
        String exerciseName,
        ExerciseKind kind,
        Skill skill,
        Integer reps,
        BigDecimal weightKg,
        Integer durationSeconds,
        Instant performedAt) {}

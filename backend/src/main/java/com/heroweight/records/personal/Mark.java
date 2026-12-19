package com.heroweight.records.personal;

import com.heroweight.records.Measure;
import com.heroweight.training.ExerciseKind;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * The best set of one exercise in one workout, by one measure. A workout has one mark per exercise
 * and measure; a personal record is the highest mark among the workouts that count.
 *
 * @param exerciseName the name of the exercise when the workout was finished, for a sentence about the set
 * @param value what the measure ranks by: kilograms, reps or seconds
 * @param reps the reps of the set the mark is from, or null for a hold
 * @param weightKg the weight of that set, or the weight added; null when there was none
 * @param seconds how long that set was held, or null for anything but a hold
 */
public record Mark(
        UUID exerciseId,
        String exerciseName,
        ExerciseKind kind,
        Measure measure,
        BigDecimal value,
        Integer reps,
        BigDecimal weightKg,
        Integer seconds) {

    /** Whether this mark is higher than the other, which is of the same exercise and measure. */
    public boolean beats(Mark other) {
        return value.compareTo(other.value) > 0;
    }
}

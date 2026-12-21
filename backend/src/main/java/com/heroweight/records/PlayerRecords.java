package com.heroweight.records;

import com.heroweight.records.personal.Mark;
import com.heroweight.records.personal.PersonalRecords;
import com.heroweight.training.ExerciseKind;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a module that shows a player's profile may ask records: the player's latest personal records,
 * as anybody may see them ({@code docs/decisions/0054}). Never set against what the player weighs,
 * which is theirs alone, and without the workouts they are from.
 */
@Service
public class PlayerRecords {

    /**
     * A record as it stands: the best set of an exercise by one measure.
     *
     * @param value what the measure ranks by: kilograms, reps or seconds
     * @param reps the reps of the set, or null for a hold
     * @param weightKg the weight of the set, or the weight added; null when there was none
     * @param seconds how long the set was held, or null for anything but a hold
     */
    public record Best(
            Measure measure, BigDecimal value, Integer reps, BigDecimal weightKg, Integer seconds, Instant achievedAt) {}

    /** @param exerciseName the name the exercise had when the player last did it */
    public record OfExercise(UUID exerciseId, String exerciseName, ExerciseKind kind, List<Best> bests) {}

    private final PersonalRecords records;

    PlayerRecords(PersonalRecords records) {
        this.records = records;
    }

    /** The exercises with the latest records, the latest first, as many as asked for at most. */
    @Transactional(readOnly = true)
    public List<OfExercise> latest(UUID userId, int limit) {
        return records.of(userId).stream()
                .limit(limit)
                .map(exercise -> new OfExercise(
                        exercise.exerciseId(),
                        exercise.exerciseName(),
                        exercise.kind(),
                        exercise.bests().stream()
                                .map(best -> {
                                    Mark mark = best.mark();
                                    return new Best(
                                            mark.measure(),
                                            mark.value(),
                                            mark.reps(),
                                            mark.weightKg(),
                                            mark.seconds(),
                                            best.achievedAt());
                                })
                                .toList()))
                .toList();
    }
}

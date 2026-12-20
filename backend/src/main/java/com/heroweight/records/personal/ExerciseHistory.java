package com.heroweight.records.personal;

import com.heroweight.platform.ApiException;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.FinishedWorkouts;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * How one exercise of a player has developed, workout by workout. Like a record it is worked out
 * when it is asked for, from the workouts that count right now: one that is deleted, held or taken
 * back is not in it, so the history never shows a set that the records do not know.
 */
@Service
public class ExerciseHistory {

    /**
     * What one workout had of the exercise.
     *
     * @param at when the workout counted as done
     * @param volumeKg the weight of every set times its reps; zero for sets without weight
     * @param marks its best set by each measure it has one for
     */
    public record Session(UUID workoutId, Instant at, int sets, BigDecimal volumeKg, List<Mark> marks) {}

    /** @param sessions at least one, the earliest first */
    public record OfExercise(UUID exerciseId, String exerciseName, ExerciseKind kind, List<Session> sessions) {}

    private final RecordBook book;
    private final FinishedWorkouts workouts;

    ExerciseHistory(RecordBook book, FinishedWorkouts workouts) {
        this.book = book;
        this.workouts = workouts;
    }

    @Transactional(readOnly = true)
    public OfExercise of(UUID userId, UUID exerciseId) {
        Map<UUID, FinishedWorkouts.Work> work = workouts.workOn(userId, exerciseId);
        List<Session> sessions = new ArrayList<>();
        for (RecordedWorkout workout : book.counting(userId)) {
            List<Mark> marks = workout.marks().stream()
                    .filter(mark -> mark.exerciseId().equals(exerciseId))
                    .toList();
            FinishedWorkouts.Work done = work.get(workout.getId());
            // Without its sets it was deleted a moment ago, and records hears of it next.
            if (!marks.isEmpty() && done != null) {
                sessions.add(new Session(
                        workout.getId(), workout.getOccurredAt(), done.sets(), done.volumeKg(), marks));
            }
        }
        if (sessions.isEmpty()) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND, "exercise_not_done", "No session that counts has this exercise.");
        }
        // The name the exercise had the last time the player did it.
        Mark latest = sessions.getLast().marks().getFirst();
        return new OfExercise(exerciseId, latest.exerciseName(), latest.kind(), List.copyOf(sessions));
    }
}

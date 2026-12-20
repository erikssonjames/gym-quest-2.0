package com.heroweight.records.personal;

import com.heroweight.identity.UserDirectory;
import com.heroweight.platform.ApiException;
import com.heroweight.records.analysis.Load;
import com.heroweight.records.analysis.Period;
import com.heroweight.records.rules.RecordRulesInForce;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.FinishedWorkouts;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
     * @param averageWeightKg the weight of an average rep of its working sets; null for anything but a lift
     * @param marks its best set by each measure it has one for
     */
    public record Session(
            UUID workoutId, Instant at, int sets, BigDecimal volumeKg, BigDecimal averageWeightKg, List<Mark> marks) {}

    /** A workout from before the charts begin: that it was done, and where to read it. */
    public record Earlier(UUID workoutId, Instant at, int sets) {}

    /**
     * @param chartsFrom the first day the charts cover, or null when they cover everything
     * @param sessions the ones for the charts, the earliest first
     * @param earlier the ones from before that day, the earliest first
     */
    public record OfExercise(
            UUID exerciseId,
            String exerciseName,
            ExerciseKind kind,
            LocalDate chartsFrom,
            List<Session> sessions,
            List<Earlier> earlier) {}

    private final RecordBook book;
    private final FinishedWorkouts workouts;
    private final UserDirectory users;
    private final RecordRulesInForce rules;
    private final Clock clock;

    ExerciseHistory(
            RecordBook book, FinishedWorkouts workouts, UserDirectory users, RecordRulesInForce rules, Clock clock) {
        this.book = book;
        this.workouts = workouts;
        this.users = users;
        this.rules = rules;
        this.clock = clock;
    }

    /** @param everything whether the charts go back to the first session, or only as far as they do for everybody */
    @Transactional(readOnly = true)
    public OfExercise of(UUID userId, UUID exerciseId, boolean everything) {
        ZoneId zone = users.timeZoneOf(userId);
        LocalDate chartsFrom = everything
                ? null
                : Period.last(rules.get().analysis().freeDays(), LocalDate.ofInstant(clock.instant(), zone))
                        .from();
        Map<UUID, List<DoneSet>> sets = workouts.setsOf(userId, exerciseId);
        List<Session> sessions = new ArrayList<>();
        List<Earlier> earlier = new ArrayList<>();
        Mark latest = null;
        for (RecordedWorkout workout : book.counting(userId)) {
            List<Mark> marks = workout.marks().stream()
                    .filter(mark -> mark.exerciseId().equals(exerciseId))
                    .toList();
            List<DoneSet> done = sets.get(workout.getId());
            // Without its sets it was deleted a moment ago, and records hears of it next.
            if (marks.isEmpty() || done == null) {
                continue;
            }
            latest = marks.getFirst();
            Instant at = workout.getOccurredAt();
            if (chartsFrom != null && LocalDate.ofInstant(at, zone).isBefore(chartsFrom)) {
                earlier.add(new Earlier(workout.getId(), at, done.size()));
            } else {
                sessions.add(new Session(
                        workout.getId(),
                        at,
                        done.size(),
                        Load.of(done).volumeKg(),
                        latest.kind() == ExerciseKind.WEIGHTS ? averageWeightOf(done) : null,
                        marks));
            }
        }
        if (latest == null) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND, "exercise_not_done", "No session that counts has this exercise.");
        }
        // The name is the one the exercise had the last time the player did it.
        return new OfExercise(
                exerciseId, latest.exerciseName(), latest.kind(), chartsFrom, List.copyOf(sessions), List.copyOf(earlier));
    }

    private BigDecimal averageWeightOf(List<DoneSet> session) {
        return Load.ofWorkingSets(session, rules.get().analysis().workingSetPercent())
                .averageKg();
    }
}

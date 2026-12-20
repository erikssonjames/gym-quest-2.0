package com.heroweight.records;

import com.heroweight.records.analysis.WeekCount;
import com.heroweight.records.personal.RecordBook;
import com.heroweight.records.personal.RecordedWorkout;
import com.heroweight.records.personal.RecordedWorkoutRepository;
import com.heroweight.records.rules.RecordRulesInForce;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Exercises;
import com.heroweight.training.FinishedWorkouts;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import com.heroweight.training.Muscle;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a week of a player's training came to, next to the weeks before it, for the weekly report. The
 * numbers mean what they mean in the training analysis ({@code docs/decisions/0052}): they are worked
 * out from the sessions that count right now and were done before the week ended.
 *
 * <p>The report keeps these records as JSON. Renaming a field of one changes what is read from a
 * report that was written before: {@code ContentsTests} reads one of those.
 */
@Service
public class TrainingWeeks {

    /** The Monday a week begins with, and the two moments it lies between. {@code to} is the first that is not in it. */
    public record Span(LocalDate monday, ZoneId zone, Instant from, Instant to) {}

    /** @param minutes how long it took, by the phone's word */
    public record Session(UUID workoutId, Instant at, LocalDate day, int sets, long minutes) {}

    /** What is counted of a week. */
    public enum Count {
        SESSIONS,
        TRAINING_DAYS,
        SETS,
        /** Kilograms times reps. */
        VOLUME,
        /** Of all sessions together. */
        MINUTES
    }

    /**
     * One count of the week next to the weeks before it.
     *
     * @param lastWeek zero when nothing was done then; null when the player had not started yet
     * @param average of the weeks an average is taken of; null until the player has that many behind them
     */
    public record Compared(Count count, BigDecimal value, BigDecimal lastWeek, BigDecimal average) {}

    /** A record the week set, as a sentence, and the session it was set in. */
    public record Broken(UUID workoutId, UUID exerciseId, String text) {}

    /** What one session reached. */
    public record Reached(UUID workoutId, LocalDate day, BigDecimal value) {}

    /**
     * An exercise whose best of the last weeks is above its best of as many weeks before them.
     *
     * @param percent how far above, as a share of the one before
     * @param sessions how many sessions with the exercise the two are the best of
     */
    public record Improved(
            UUID exerciseId,
            String exerciseName,
            ExerciseKind kind,
            Measure measure,
            Reached before,
            Reached now,
            BigDecimal percent,
            int sessions) {}

    /**
     * An exercise whose best has stood for a while.
     *
     * @param sessions how many sessions came after the best
     */
    public record Plateau(
            UUID exerciseId, String exerciseName, ExerciseKind kind, Measure measure, Reached best, int sessions) {}

    /**
     * How much the week trained one muscle.
     *
     * @param averageDirectSets null until there are enough weeks to take an average of
     */
    public record MuscleSets(Muscle muscle, int directSets, int indirectSets, BigDecimal averageDirectSets) {}

    /** On how many days of a week the player trained. */
    public record DaysTrained(LocalDate monday, int days) {}

    /**
     * @param firstWeek the Monday of the first week the player trained in
     * @param averagesFrom the Monday of the first week that has averages to be compared with
     * @param sessions the earliest first; there is at least one
     * @param muscles the ones the week trained, and the ones it usually does
     * @param weeks the last weeks up to this one, the earliest first, none from before the player started
     * @param improvements the strongest first
     * @param plateaus the longest first
     */
    public record Week(
            LocalDate firstWeek,
            LocalDate averagesFrom,
            List<Session> sessions,
            List<Compared> counts,
            List<Broken> records,
            List<Improved> improvements,
            List<MuscleSets> muscles,
            List<DaysTrained> weeks,
            List<Plateau> plateaus) {}

    private final RecordBook book;
    private final RecordedWorkoutRepository workouts;
    private final FinishedWorkouts finished;
    private final Exercises exercises;
    private final RecordRulesInForce rules;

    TrainingWeeks(
            RecordBook book,
            RecordedWorkoutRepository workouts,
            FinishedWorkouts finished,
            Exercises exercises,
            RecordRulesInForce rules) {
        this.book = book;
        this.workouts = workouts;
        this.finished = finished;
        this.exercises = exercises;
        this.rules = rules;
    }

    /** What a week came to. Empty when no session of it counts. */
    @Transactional(readOnly = true)
    public Optional<Week> of(UUID userId, Span week) {
        List<RecordedWorkout> counting = book.counting(userId).stream()
                .filter(workout -> workout.getOccurredAt().isBefore(week.to()))
                .toList();
        WeekCount count = new WeekCount(week, rules.get());
        List<UUID> asked = count.countedInFull(counting);
        Map<UUID, List<DoneSet>> sets = finished.setsIn(userId, asked);
        return count.of(
                counting,
                sets,
                finished.timesOf(userId, asked),
                exercises.trainedBy(sets.values().stream()
                        .flatMap(Collection::stream)
                        .map(DoneSet::exerciseId)
                        .collect(Collectors.toSet())));
    }

    /**
     * When a workout of this player counts as done, also for one that no longer counts or is gone. Empty
     * when records never heard when it was.
     */
    @Transactional(readOnly = true)
    public Optional<Instant> doneAt(UUID userId, UUID workoutId) {
        return workouts.findById(workoutId)
                .filter(workout -> workout.getUserId().equals(userId))
                .map(RecordedWorkout::getOccurredAt);
    }
}

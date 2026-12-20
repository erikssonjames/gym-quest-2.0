package com.heroweight.records.analysis;

import com.heroweight.identity.UserDirectory;
import com.heroweight.records.personal.RecordBook;
import com.heroweight.training.Exercises;
import com.heroweight.training.Exercises.Trains;
import com.heroweight.training.FinishedWorkouts;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import com.heroweight.training.FinishedWorkouts.Times;
import com.heroweight.training.Muscle;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What all of a player's training in a period comes to: how much, on which days, of which exercises
 * and for which muscles, next to another period. Worked out when it is asked for, from the workouts
 * that count right now, so a deleted one is not in it.
 */
@Service
public class TrainingAnalysis {

    /** @param minutes how long it took, by the phone's word */
    public record Session(UUID workoutId, Instant at, LocalDate day, int sets, long minutes) {}

    /** How often one exercise was done. */
    public record Frequency(UUID exerciseId, String exerciseName, int sessions, int sessionsBefore, int sets) {}

    /** One muscle in the period and in the one it is compared with. */
    public record MuscleCompared(MuscleWork now, MuscleWork before) {}

    /**
     * @param firstDay the day of the player's first session that counts, or null without one
     * @param weeks how many weeks, from Monday, the period touches
     * @param weeksTrained in how many of them there was a session
     * @param sessions the earliest first
     * @param exercises the one done most often first; one that was only done in the other period is not in it
     * @param muscles every muscle there is, also one that was not trained
     */
    public record Result(
            Period period,
            Period baseline,
            LocalDate firstDay,
            List<Compared> figures,
            int weeks,
            int weeksTrained,
            List<Session> sessions,
            List<Frequency> exercises,
            List<MuscleCompared> muscles) {}

    /** The sets of one exercise in one session, as they trained a muscle. */
    public record ExerciseSets(UUID exerciseId, String exerciseName, boolean direct, List<DoneSet> sets) {}

    public record SessionSets(UUID workoutId, Instant at, List<ExerciseSets> exercises) {}

    /**
     * Every set that trained one muscle.
     *
     * @param sessions the latest first
     */
    public record OfMuscle(MuscleWork work, Period period, List<SessionSets> sessions) {}

    /** A workout that counts, and the day it counts for. */
    private record Counted(UUID workoutId, Instant at, LocalDate day) {}

    private final RecordBook book;
    private final FinishedWorkouts workouts;
    private final Exercises exercises;
    private final UserDirectory users;

    TrainingAnalysis(RecordBook book, FinishedWorkouts workouts, Exercises exercises, UserDirectory users) {
        this.book = book;
        this.workouts = workouts;
        this.exercises = exercises;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public Result of(UUID userId, Period period, Period baseline) {
        List<Counted> counted = counted(userId);
        List<UUID> asked = counted.stream()
                .filter(workout -> period.contains(workout.day()) || baseline.contains(workout.day()))
                .map(Counted::workoutId)
                .toList();
        Map<UUID, List<DoneSet>> sets = workouts.setsIn(userId, asked);
        Map<UUID, Times> times = workouts.timesOf(userId, asked);
        Map<UUID, Trains> trains = trainedIn(sets);

        List<Session> now = sessions(counted, period, sets, times);
        List<Session> then = sessions(counted, baseline, sets, times);
        List<List<DoneSet>> setsNow = setsOf(now, sets);
        List<List<DoneSet>> setsThen = setsOf(then, sets);
        return new Result(
                period,
                baseline,
                counted.isEmpty() ? null : counted.getFirst().day(),
                List.of(
                        Compared.count(Metric.SESSIONS, now.size(), then.size()),
                        ExerciseAnalysis.perWeek(now.size(), period, then.size(), baseline),
                        Compared.count(Metric.TRAINING_DAYS, days(now), days(then)),
                        Compared.count(Metric.SETS, sets(now), sets(then)),
                        new Compared(Metric.VOLUME, volume(setsNow), volume(setsThen)),
                        new Compared(Metric.SESSION_MINUTES, medianMinutes(now), medianMinutes(then))),
                weeks(period),
                weeksTrained(now),
                now,
                frequencies(setsNow, setsThen, trains),
                Stream.of(Muscle.values())
                        .map(muscle -> new MuscleCompared(
                                MuscleWork.of(muscle, setsNow, trains), MuscleWork.of(muscle, setsThen, trains)))
                        .toList());
    }

    /** Every set behind the numbers of one muscle, to be read session by session. */
    @Transactional(readOnly = true)
    public OfMuscle ofMuscle(UUID userId, Muscle muscle, Period period) {
        List<Counted> counted = counted(userId).stream()
                .filter(workout -> period.contains(workout.day()))
                .toList();
        Map<UUID, List<DoneSet>> sets =
                workouts.setsIn(userId, counted.stream().map(Counted::workoutId).toList());
        Map<UUID, Trains> trains = trainedIn(sets);
        List<SessionSets> sessions = new ArrayList<>();
        for (Counted workout : counted.reversed()) {
            Map<UUID, List<DoneSet>> byExercise = sets.getOrDefault(workout.workoutId(), List.of()).stream()
                    .collect(Collectors.groupingBy(DoneSet::exerciseId, LinkedHashMap::new, Collectors.toList()));
            List<ExerciseSets> found = new ArrayList<>();
            byExercise.forEach((exerciseId, done) -> {
                Trains exercise = trains.get(exerciseId);
                boolean direct = exercise.primary().contains(muscle);
                if (direct || exercise.secondary().contains(muscle)) {
                    found.add(new ExerciseSets(exerciseId, exercise.name(), direct, List.copyOf(done)));
                }
            });
            if (!found.isEmpty()) {
                sessions.add(new SessionSets(workout.workoutId(), workout.at(), List.copyOf(found)));
            }
        }
        return new OfMuscle(MuscleWork.of(muscle, sets.values(), trains), period, List.copyOf(sessions));
    }

    /** The earliest first. */
    private List<Counted> counted(UUID userId) {
        ZoneId zone = users.timeZoneOf(userId);
        return book.counting(userId).stream()
                .map(workout -> new Counted(
                        workout.getId(), workout.getOccurredAt(), LocalDate.ofInstant(workout.getOccurredAt(), zone)))
                .toList();
    }

    private Map<UUID, Trains> trainedIn(Map<UUID, List<DoneSet>> sets) {
        Set<UUID> done = sets.values().stream()
                .flatMap(Collection::stream)
                .map(DoneSet::exerciseId)
                .collect(Collectors.toSet());
        return exercises.trainedBy(done);
    }

    /** A workout without its sets was deleted a moment ago, and records hears of it next. */
    private static List<Session> sessions(
            List<Counted> counted, Period period, Map<UUID, List<DoneSet>> sets, Map<UUID, Times> times) {
        return counted.stream()
                .filter(workout -> period.contains(workout.day()))
                .filter(workout -> sets.containsKey(workout.workoutId()) && times.containsKey(workout.workoutId()))
                .map(workout -> new Session(
                        workout.workoutId(),
                        workout.at(),
                        workout.day(),
                        sets.get(workout.workoutId()).size(),
                        minutes(times.get(workout.workoutId()))))
                .toList();
    }

    private static List<List<DoneSet>> setsOf(List<Session> sessions, Map<UUID, List<DoneSet>> sets) {
        return sessions.stream().map(session -> sets.get(session.workoutId())).toList();
    }

    private static long minutes(Times times) {
        return Math.max(0, Duration.between(times.startedAt(), times.finishedAt()).toMinutes());
    }

    private static long days(List<Session> sessions) {
        return sessions.stream().map(Session::day).distinct().count();
    }

    private static long sets(List<Session> sessions) {
        return sessions.stream().mapToLong(Session::sets).sum();
    }

    private static BigDecimal volume(List<List<DoneSet>> sessions) {
        return sessions.stream().map(Load::of).reduce(Load.NONE, Load::plus).volumeKg();
    }

    /** The length in the middle; of an even number the average of the two there. Null without a session. */
    private static BigDecimal medianMinutes(List<Session> sessions) {
        if (sessions.isEmpty()) {
            return null;
        }
        List<Long> lengths = sessions.stream().map(Session::minutes).sorted().toList();
        int middle = lengths.size() / 2;
        return lengths.size() % 2 == 1
                ? BigDecimal.valueOf(lengths.get(middle))
                : BigDecimal.valueOf(lengths.get(middle - 1) + lengths.get(middle))
                        .divide(BigDecimal.TWO, 0, RoundingMode.HALF_UP);
    }

    private static int weeks(Period period) {
        return Math.toIntExact(ChronoUnit.WEEKS.between(mondayOf(period.from()), mondayOf(period.to())) + 1);
    }

    private static int weeksTrained(List<Session> sessions) {
        return Math.toIntExact(sessions.stream()
                .map(session -> mondayOf(session.day()))
                .distinct()
                .count());
    }

    private static LocalDate mondayOf(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static List<Frequency> frequencies(
            List<List<DoneSet>> now, List<List<DoneSet>> then, Map<UUID, Trains> exercises) {
        Map<UUID, Integer> before = sessionsWith(then);
        Map<UUID, Integer> sets = new HashMap<>();
        now.forEach(session -> session.forEach(set -> sets.merge(set.exerciseId(), 1, Integer::sum)));
        return sessionsWith(now).entrySet().stream()
                .map(done -> new Frequency(
                        done.getKey(),
                        exercises.get(done.getKey()).name(),
                        done.getValue(),
                        before.getOrDefault(done.getKey(), 0),
                        sets.get(done.getKey())))
                .sorted(Comparator.comparing(Frequency::sessions)
                        .thenComparing(Frequency::sets)
                        .reversed()
                        .thenComparing(Frequency::exerciseName))
                .toList();
    }

    /** How many of these sessions had each exercise. */
    private static Map<UUID, Integer> sessionsWith(List<List<DoneSet>> sessions) {
        Map<UUID, Integer> found = new HashMap<>();
        sessions.forEach(session -> session.stream()
                .map(DoneSet::exerciseId)
                .distinct()
                .forEach(exerciseId -> found.merge(exerciseId, 1, Integer::sum)));
        return found;
    }
}

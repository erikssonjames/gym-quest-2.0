package com.heroweight.records.analysis;

import com.heroweight.records.Measure;
import com.heroweight.records.TrainingWeeks.Broken;
import com.heroweight.records.TrainingWeeks.Compared;
import com.heroweight.records.TrainingWeeks.Count;
import com.heroweight.records.TrainingWeeks.DaysTrained;
import com.heroweight.records.TrainingWeeks.Improved;
import com.heroweight.records.TrainingWeeks.MuscleSets;
import com.heroweight.records.TrainingWeeks.Plateau;
import com.heroweight.records.TrainingWeeks.Reached;
import com.heroweight.records.TrainingWeeks.Session;
import com.heroweight.records.TrainingWeeks.Span;
import com.heroweight.records.TrainingWeeks.Week;
import com.heroweight.records.personal.InWords;
import com.heroweight.records.personal.Mark;
import com.heroweight.records.personal.PersonalRecords;
import com.heroweight.records.personal.RecordedWorkout;
import com.heroweight.records.rules.RecordRules;
import com.heroweight.training.Exercises.Trains;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import com.heroweight.training.FinishedWorkouts.Times;
import com.heroweight.training.Muscle;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Counts a week of training and the weeks before it. Nothing is asked for here: the same sessions give
 * the same week.
 */
public final class WeekCount {

    /** A workout that counts, the day it belongs to, and that day's week as weeks before this one: 0 for this. */
    private record Placed(RecordedWorkout workout, LocalDate day, int weeksBack) {}

    /** One exercise over all of the time up to the end of the week. */
    private record Followed(Mark latest, Measure measure, List<PlacedPoint> points) {}

    private record PlacedPoint(Trend.Point point, int weeksBack) {}

    private final Span week;
    private final RecordRules rules;

    public WeekCount(Span week, RecordRules rules) {
        this.week = week;
        this.rules = rules;
    }

    /** The sessions whose sets are counted one by one: the week's, and those of the weeks an average is taken of. */
    public List<UUID> countedInFull(List<RecordedWorkout> counting) {
        return placed(counting).stream()
                .filter(one -> one.weeksBack() <= rules.week().averageWeeks())
                .map(one -> one.workout().getId())
                .toList();
    }

    /**
     * @param counting every workout that counts and was done before the week ended, the earliest first
     * @param sets of the ones that are counted in full
     * @param times of the same
     * @param trains every exercise among the sets
     */
    public Optional<Week> of(
            List<RecordedWorkout> counting,
            Map<UUID, List<DoneSet>> sets,
            Map<UUID, Times> times,
            Map<UUID, Trains> trains) {
        int averaged = rules.week().averageWeeks();
        List<Placed> placed = placed(counting).stream()
                // Without its sets it was deleted a moment ago, and records hears of it next.
                .filter(one -> one.weeksBack() > averaged
                        || (sets.containsKey(one.workout().getId())
                                && times.containsKey(one.workout().getId())))
                .toList();
        List<Placed> now = back(placed, 0);
        if (now.isEmpty()) {
            return Optional.empty();
        }
        LocalDate firstWeek = monday(placed.getFirst().weeksBack());
        boolean hasLastWeek = placed.getFirst().weeksBack() >= 1;
        boolean hasAverage = placed.getFirst().weeksBack() >= averaged;

        List<Session> sessions = sessions(now, sets, times);
        Map<Integer, List<Session>> bySpan = Stream.iterate(0, back -> back + 1)
                .limit(averaged + 1L)
                .collect(Collectors.toMap(Function.identity(), back -> sessions(back(placed, back), sets, times)));
        List<Followed> followed = followed(placed);
        return Optional.of(new Week(
                firstWeek,
                firstWeek.plusWeeks(averaged),
                sessions,
                Stream.of(Count.values())
                        .map(count -> new Compared(
                                count,
                                count(count, bySpan.get(0), sets),
                                hasLastWeek ? count(count, bySpan.get(1), sets) : null,
                                hasAverage ? average(count, bySpan, sets) : null))
                        .toList(),
                records(placed, now),
                improvements(followed),
                muscles(bySpan, sets, trains, hasAverage),
                weeks(placed),
                plateaus(followed)));
    }

    /**
     * Puts every workout in its week. This week is the one between its two moments, whatever the calendar
     * says where the player has been since, so that no session is in two reports and none is in no report.
     */
    private List<Placed> placed(List<RecordedWorkout> counting) {
        LocalDate sunday = week.monday().plusDays(6);
        return counting.stream()
                .map(workout -> {
                    Instant at = workout.getOccurredAt();
                    LocalDate day = LocalDate.ofInstant(at, week.zone());
                    if (at.isBefore(week.from())) {
                        LocalDate before = day.isBefore(week.monday()) ? day : week.monday().minusDays(1);
                        return new Placed(workout, before, weeksBack(before));
                    }
                    LocalDate within = day.isBefore(week.monday()) ? week.monday() : day.isAfter(sunday) ? sunday : day;
                    return new Placed(workout, within, 0);
                })
                .toList();
    }

    private int weeksBack(LocalDate day) {
        LocalDate monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return Math.toIntExact(ChronoUnit.WEEKS.between(monday, week.monday()));
    }

    private LocalDate monday(int weeksBack) {
        return week.monday().minusWeeks(weeksBack);
    }

    private static List<Placed> back(List<Placed> placed, int weeks) {
        return placed.stream().filter(one -> one.weeksBack() == weeks).toList();
    }

    private static List<Session> sessions(
            List<Placed> placed, Map<UUID, List<DoneSet>> sets, Map<UUID, Times> times) {
        return placed.stream()
                .map(one -> {
                    UUID id = one.workout().getId();
                    Times time = times.get(id);
                    return new Session(
                            id,
                            one.workout().getOccurredAt(),
                            one.day(),
                            sets.get(id).size(),
                            Math.max(0, Duration.between(time.startedAt(), time.finishedAt()).toMinutes()));
                })
                .toList();
    }

    private static BigDecimal count(Count count, List<Session> sessions, Map<UUID, List<DoneSet>> sets) {
        return switch (count) {
            case SESSIONS -> BigDecimal.valueOf(sessions.size());
            case TRAINING_DAYS ->
                BigDecimal.valueOf(sessions.stream().map(Session::day).distinct().count());
            case SETS -> BigDecimal.valueOf(sessions.stream().mapToLong(Session::sets).sum());
            case VOLUME ->
                sessions.stream()
                        .map(session -> Load.of(sets.get(session.workoutId())))
                        .reduce(Load.NONE, Load::plus)
                        .volumeKg();
            case MINUTES -> BigDecimal.valueOf(sessions.stream().mapToLong(Session::minutes).sum());
        };
    }

    /** A week without training counts as one of nothing: the average is of weeks, not of weeks that were trained. */
    private BigDecimal average(Count count, Map<Integer, List<Session>> weeks, Map<UUID, List<DoneSet>> sets) {
        return average(Stream.iterate(1, back -> back + 1)
                .limit(rules.week().averageWeeks())
                .map(back -> count(count, weeks.get(back), sets))
                .toList());
    }

    private static BigDecimal average(List<BigDecimal> values) {
        return values.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), 1, RoundingMode.HALF_UP);
    }

    private static List<Broken> records(List<Placed> placed, List<Placed> now) {
        Set<UUID> among = now.stream().map(one -> one.workout().getId()).collect(Collectors.toSet());
        return PersonalRecords.broken(placed.stream().map(Placed::workout).toList(), among).stream()
                .map(found -> new Broken(
                        found.workoutId(), found.record().mark().exerciseId(), InWords.broken(found.record())))
                .toList();
    }

    /** The exercises the week had, each with what every session up to now reached by the measure it is followed by. */
    private static List<Followed> followed(List<Placed> placed) {
        Map<UUID, List<PlacedPoint>> points = new LinkedHashMap<>();
        Map<UUID, Mark> latest = new LinkedHashMap<>();
        for (Placed one : placed) {
            for (Mark mark : one.workout().marks()) {
                if (mark.measure() == ExerciseAnalysis.followed(mark.kind())) {
                    latest.put(mark.exerciseId(), mark);
                    points.computeIfAbsent(mark.exerciseId(), id -> new ArrayList<>())
                            .add(new PlacedPoint(
                                    new Trend.Point(one.workout().getId(), one.day(), mark.value()), one.weeksBack()));
                }
            }
        }
        List<Followed> followed = new ArrayList<>();
        points.forEach((exerciseId, found) -> {
            if (found.getLast().weeksBack() == 0) {
                Mark mark = latest.get(exerciseId);
                followed.add(new Followed(mark, mark.measure(), found));
            }
        });
        return followed;
    }

    private List<Improved> improvements(List<Followed> followed) {
        int half = rules.week().averageWeeks();
        List<Improved> improved = new ArrayList<>();
        for (Followed exercise : followed) {
            List<Trend.Point> now = exercise.points().stream()
                    .filter(one -> one.weeksBack() < half)
                    .map(PlacedPoint::point)
                    .toList();
            List<Trend.Point> before = exercise.points().stream()
                    .filter(one -> one.weeksBack() >= half && one.weeksBack() < 2 * half)
                    .map(PlacedPoint::point)
                    .toList();
            int sessions = now.size() + before.size();
            if (before.isEmpty() || sessions < rules.analysis().trendSessions()) {
                continue;
            }
            Trend.Point best = best(now);
            Trend.Point old = best(before);
            BigDecimal share = best.value()
                    .subtract(old.value())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(old.value(), 1, RoundingMode.HALF_UP);
            if (share.signum() > 0 && share.doubleValue() >= rules.analysis().levelPercent()) {
                improved.add(new Improved(
                        exercise.latest().exerciseId(),
                        exercise.latest().exerciseName(),
                        exercise.latest().kind(),
                        exercise.measure(),
                        reached(old),
                        reached(best),
                        share,
                        sessions));
            }
        }
        return improved.stream()
                .sorted(Comparator.comparing(Improved::percent)
                        .reversed()
                        .thenComparing(Improved::exerciseName))
                .limit(rules.week().listed())
                .toList();
    }

    private List<Plateau> plateaus(List<Followed> followed) {
        List<Plateau> found = new ArrayList<>();
        for (Followed exercise : followed) {
            List<Trend.Point> points =
                    exercise.points().stream().map(PlacedPoint::point).toList();
            Trend.plateau(exercise.measure(), points, rules.analysis())
                    .ifPresent(plateau -> found.add(new Plateau(
                            exercise.latest().exerciseId(),
                            exercise.latest().exerciseName(),
                            exercise.latest().kind(),
                            exercise.measure(),
                            reached(plateau.best()),
                            plateau.sessions())));
        }
        return found.stream()
                .sorted(Comparator.comparing(Plateau::sessions).reversed().thenComparing(Plateau::exerciseName))
                .limit(rules.week().listed())
                .toList();
    }

    /** The highest. Of two that are level the earlier one. There is at least one, and none is zero. */
    private static Trend.Point best(List<Trend.Point> points) {
        return points.stream()
                .reduce((held, next) -> next.value().compareTo(held.value()) > 0 ? next : held)
                .orElseThrow();
    }

    private static Reached reached(Trend.Point point) {
        return new Reached(point.workoutId(), point.day(), point.value());
    }

    private List<MuscleSets> muscles(
            Map<Integer, List<Session>> weeks,
            Map<UUID, List<DoneSet>> sets,
            Map<UUID, Trains> trains,
            boolean hasAverage) {
        List<MuscleSets> found = new ArrayList<>();
        for (Muscle muscle : Muscle.values()) {
            MuscleWork now = work(muscle, weeks.get(0), sets, trains);
            BigDecimal average = !hasAverage
                    ? null
                    : average(Stream.iterate(1, back -> back + 1)
                            .limit(rules.week().averageWeeks())
                            .map(back -> BigDecimal.valueOf(
                                    work(muscle, weeks.get(back), sets, trains).directSets()))
                            .toList());
            boolean usual = average != null && average.signum() > 0;
            if (now.directSets() > 0 || now.indirectSets() > 0 || usual) {
                found.add(new MuscleSets(muscle, now.directSets(), now.indirectSets(), average));
            }
        }
        return List.copyOf(found);
    }

    private static MuscleWork work(
            Muscle muscle, List<Session> sessions, Map<UUID, List<DoneSet>> sets, Map<UUID, Trains> trains) {
        return MuscleWork.of(
                muscle, sessions.stream().map(session -> sets.get(session.workoutId())).toList(), trains);
    }

    private List<DaysTrained> weeks(List<Placed> placed) {
        int first = Math.min(placed.getFirst().weeksBack(), rules.week().consistencyWeeks() - 1);
        List<DaysTrained> weeks = new ArrayList<>();
        for (int back = first; back >= 0; back--) {
            long days = back(placed, back).stream().map(Placed::day).distinct().count();
            weeks.add(new DaysTrained(monday(back), Math.toIntExact(days)));
        }
        return List.copyOf(weeks);
    }
}

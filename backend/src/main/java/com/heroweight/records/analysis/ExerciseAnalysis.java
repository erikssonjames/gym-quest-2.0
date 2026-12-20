package com.heroweight.records.analysis;

import com.heroweight.identity.UserDirectory;
import com.heroweight.platform.ApiException;
import com.heroweight.records.Measure;
import com.heroweight.records.personal.Mark;
import com.heroweight.records.personal.RecordBook;
import com.heroweight.records.personal.RecordedWorkout;
import com.heroweight.records.rules.RecordRules;
import com.heroweight.records.rules.RecordRulesInForce;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.FinishedWorkouts;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What the sessions of one exercise say: one period next to another, which way it goes, and when each
 * record was set. Worked out when it is asked for, from the workouts that count right now, like the
 * records themselves.
 */
@Service
public class ExerciseAnalysis {

    /**
     * A best that beat the one before it.
     *
     * @param previous what it beat; null for the first there was
     */
    public record Step(Mark mark, UUID workoutId, Instant at, BigDecimal previous) {}

    /**
     * @param firstDay when the exercise was first done
     * @param timesBodyweight the best estimate of the period as a multiple of what the player weighs today; null
     *     when they have not told, and for anything but a lift
     * @param plateau the one the player is on now, whichever period is asked about; null when there is none
     * @param records of every measure and from all of the time, the latest first
     */
    public record Result(
            UUID exerciseId,
            String exerciseName,
            ExerciseKind kind,
            Period period,
            Period baseline,
            LocalDate firstDay,
            List<Compared> figures,
            BigDecimal timesBodyweight,
            Trend trend,
            Trend.Plateau plateau,
            List<Step> records) {}

    private record Session(UUID workoutId, Instant at, LocalDate day, List<DoneSet> sets, List<Mark> marks) {

        /** Null when it has no set of that measure. */
        BigDecimal best(Measure measure) {
            return marks.stream()
                    .filter(mark -> mark.measure() == measure)
                    .map(Mark::value)
                    .findFirst()
                    .orElse(null);
        }
    }

    private final RecordBook book;
    private final FinishedWorkouts workouts;
    private final UserDirectory users;
    private final RecordRulesInForce rules;

    ExerciseAnalysis(RecordBook book, FinishedWorkouts workouts, UserDirectory users, RecordRulesInForce rules) {
        this.book = book;
        this.workouts = workouts;
        this.users = users;
        this.rules = rules;
    }

    @Transactional(readOnly = true)
    public Result of(UUID userId, UUID exerciseId, Period period, Period baseline) {
        List<Session> sessions = sessions(userId, exerciseId);
        if (sessions.isEmpty()) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND, "exercise_not_done", "No session that counts has this exercise.");
        }
        RecordRules.Analysis analysis = rules.get().analysis();
        // The name the exercise had the last time the player did it.
        Mark latest = sessions.getLast().marks().getFirst();
        ExerciseKind kind = latest.kind();
        List<Session> now = during(sessions, period);
        Measure followed = followed(kind);
        return new Result(
                exerciseId,
                latest.exerciseName(),
                kind,
                period,
                baseline,
                sessions.getFirst().day(),
                figures(kind, now, period, during(sessions, baseline), baseline, analysis),
                timesBodyweight(userId, best(now, Measure.ONE_REP_MAX)),
                Trend.of(followed, points(now, followed), analysis),
                Trend.plateau(followed, points(sessions, followed), analysis).orElse(null),
                steps(sessions));
    }

    private List<Session> sessions(UUID userId, UUID exerciseId) {
        ZoneId zone = users.timeZoneOf(userId);
        Map<UUID, List<DoneSet>> sets = workouts.setsOf(userId, exerciseId);
        List<Session> sessions = new ArrayList<>();
        for (RecordedWorkout workout : book.counting(userId)) {
            // Without its sets it was deleted a moment ago, and records hears of it next.
            List<DoneSet> done = sets.get(workout.getId());
            if (done == null) {
                continue;
            }
            List<Mark> marks = workout.marks().stream()
                    .filter(mark -> mark.exerciseId().equals(exerciseId))
                    .toList();
            if (!marks.isEmpty()) {
                Instant at = workout.getOccurredAt();
                sessions.add(new Session(workout.getId(), at, LocalDate.ofInstant(at, zone), done, marks));
            }
        }
        return sessions;
    }

    /** Only a lift has the estimate, and what somebody weighs is only read where there is one. */
    private BigDecimal timesBodyweight(UUID userId, BigDecimal oneRepMax) {
        return oneRepMax == null
                ? null
                : users.bodyweightOf(userId)
                        .map(bodyweightKg -> oneRepMax.divide(bodyweightKg, 2, RoundingMode.HALF_UP))
                        .orElse(null);
    }

    private static List<Session> during(List<Session> sessions, Period period) {
        return sessions.stream().filter(session -> period.contains(session.day())).toList();
    }

    /** What an exercise is about, and so what its direction is read from. */
    private static Measure followed(ExerciseKind kind) {
        return switch (kind) {
            case WEIGHTS -> Measure.ONE_REP_MAX;
            case BODYWEIGHT -> Measure.REPS;
            case HOLD -> Measure.SECONDS;
        };
    }

    private static List<Trend.Point> points(List<Session> sessions, Measure measure) {
        return sessions.stream()
                .filter(session -> session.best(measure) != null)
                .map(session -> new Trend.Point(session.workoutId(), session.day(), session.best(measure)))
                .toList();
    }

    private static List<Compared> figures(
            ExerciseKind kind,
            List<Session> now,
            Period period,
            List<Session> then,
            Period baseline,
            RecordRules.Analysis rules) {
        List<Compared> figures = new ArrayList<>();
        figures.add(Compared.count(Metric.SESSIONS, now.size(), then.size()));
        figures.add(perWeek(now.size(), period, then.size(), baseline));
        figures.add(Compared.count(Metric.SETS, sets(now), sets(then)));
        switch (kind) {
            case WEIGHTS -> {
                figures.add(new Compared(Metric.VOLUME, volume(now), volume(then)));
                figures.add(new Compared(
                        Metric.AVERAGE_WEIGHT, averageWeight(now, rules), averageWeight(then, rules)));
                figures.add(bests(Metric.HEAVIEST, now, then, Measure.WEIGHT));
                figures.add(bests(Metric.ONE_REP_MAX, now, then, Measure.ONE_REP_MAX));
            }
            case BODYWEIGHT -> {
                figures.add(bests(Metric.MOST_REPS, now, then, Measure.REPS));
                Compared added = bests(Metric.HEAVIEST, now, then, Measure.WEIGHT);
                // Somebody who never adds weight is not told that they added none.
                if (added.value() != null || added.before() != null) {
                    figures.add(added);
                }
            }
            case HOLD -> figures.add(bests(Metric.LONGEST_HOLD, now, then, Measure.SECONDS));
        }
        return List.copyOf(figures);
    }

    static Compared perWeek(int sessions, Period period, int sessionsBefore, Period baseline) {
        return Compared.rounded(
                Metric.SESSIONS_PER_WEEK, weekly(sessions, period), weekly(sessionsBefore, baseline), 1);
    }

    private static BigDecimal weekly(int sessions, Period period) {
        return BigDecimal.valueOf(sessions * 7L).divide(BigDecimal.valueOf(period.days()), MathContext.DECIMAL64);
    }

    private static long sets(List<Session> sessions) {
        return sessions.stream().mapToLong(session -> session.sets().size()).sum();
    }

    private static BigDecimal volume(List<Session> sessions) {
        return sessions.stream()
                .map(session -> Load.of(session.sets()))
                .reduce(Load.NONE, Load::plus)
                .volumeKg();
    }

    private static BigDecimal averageWeight(List<Session> sessions, RecordRules.Analysis rules) {
        return sessions.stream()
                .map(session -> Load.ofWorkingSets(session.sets(), rules.workingSetPercent()))
                .reduce(Load.NONE, Load::plus)
                .averageKg();
    }

    private static Compared bests(Metric metric, List<Session> now, List<Session> then, Measure measure) {
        return new Compared(metric, best(now, measure), best(then, measure));
    }

    private static BigDecimal best(List<Session> sessions, Measure measure) {
        return sessions.stream()
                .map(session -> session.best(measure))
                .filter(Objects::nonNull)
                .max(BigDecimal::compareTo)
                .orElse(null);
    }

    private static List<Step> steps(List<Session> earliestFirst) {
        Map<Measure, BigDecimal> standing = new EnumMap<>(Measure.class);
        List<Step> steps = new ArrayList<>();
        for (Session session : earliestFirst) {
            for (Mark mark : session.marks()) {
                BigDecimal previous = standing.get(mark.measure());
                if (previous == null || mark.value().compareTo(previous) > 0) {
                    standing.put(mark.measure(), mark.value());
                    steps.add(new Step(mark, session.workoutId(), session.at(), previous));
                }
            }
        }
        return List.copyOf(steps.reversed());
    }
}

package com.heroweight.records.personal;

import com.heroweight.records.Measure;
import com.heroweight.records.rules.RecordRules;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.LoggedSet;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Works out the marks of a workout: for each exercise, its best set by every measure the exercise
 * has. Nothing here looks at other workouts.
 */
public final class Marks {

    private record Key(UUID exerciseId, Measure measure) {}

    private Marks() {}

    /** The marks of these sets, in the order their exercises first came up, each exercise's by measure. */
    public static List<Mark> of(List<LoggedSet> sets, RecordRules rules) {
        Map<Key, Mark> best = new LinkedHashMap<>();
        for (LoggedSet set : sets) {
            for (Mark mark : marksOf(set, rules)) {
                best.merge(new Key(mark.exerciseId(), mark.measure()), mark, (held, next) -> better(held, next));
            }
        }
        List<Mark> marks = new ArrayList<>(best.values());
        // A stable sort: exercises stay in the order they came up.
        Map<UUID, Integer> order = new LinkedHashMap<>();
        marks.forEach(mark -> order.putIfAbsent(mark.exerciseId(), order.size()));
        marks.sort(Comparator.<Mark>comparingInt(mark -> order.get(mark.exerciseId()))
                .thenComparing(Mark::measure));
        return List.copyOf(marks);
    }

    /**
     * What a set of several reps says its player could lift once: Epley's formula, the weight plus
     * a thirtieth of it for every rep. A single rep is what it is. Empty for a set too long for the
     * formula to mean anything.
     */
    public static Optional<BigDecimal> oneRepMax(BigDecimal weightKg, int reps, RecordRules rules) {
        if (reps < 1 || reps > rules.estimate().maxReps()) {
            return Optional.empty();
        }
        if (reps == 1) {
            return Optional.of(weightKg);
        }
        return Optional.of(weightKg
                .multiply(BigDecimal.valueOf(30 + reps))
                .divide(BigDecimal.valueOf(30), 1, RoundingMode.HALF_UP));
    }

    /** What one set is by each measure its exercise has. A set that records nothing gives nothing. */
    private static List<Mark> marksOf(LoggedSet set, RecordRules rules) {
        int reps = set.reps() == null ? 0 : set.reps();
        int seconds = set.durationSeconds() == null ? 0 : set.durationSeconds();
        BigDecimal weight = set.weightKg() != null && set.weightKg().signum() > 0 ? set.weightKg() : null;
        List<Mark> marks = new ArrayList<>();
        if (set.kind() == ExerciseKind.HOLD) {
            if (seconds > 0) {
                marks.add(mark(set, Measure.SECONDS, BigDecimal.valueOf(seconds), null, weight, seconds));
            }
            return marks;
        }
        if (reps < 1) {
            return marks;
        }
        if (set.kind() == ExerciseKind.BODYWEIGHT) {
            marks.add(mark(set, Measure.REPS, BigDecimal.valueOf(reps), reps, weight, null));
        }
        if (weight != null) {
            marks.add(mark(set, Measure.WEIGHT, weight, reps, weight, null));
            if (set.kind() == ExerciseKind.WEIGHTS) {
                oneRepMax(weight, reps, rules)
                        .ifPresent(estimate -> marks.add(mark(set, Measure.ONE_REP_MAX, estimate, reps, weight, null)));
            }
        }
        return marks;
    }

    private static Mark mark(
            LoggedSet set, Measure measure, BigDecimal value, Integer reps, BigDecimal weightKg, Integer seconds) {
        return new Mark(set.exerciseId(), set.exerciseName(), set.kind(), measure, value, reps, weightKg, seconds);
    }

    /**
     * The higher of two marks. Of two that are level the harder set stays: the one with more reps,
     * then the one with more weight. Of two that are the same the earlier one stays.
     */
    private static Mark better(Mark held, Mark next) {
        int byValue = next.value().compareTo(held.value());
        if (byValue != 0) {
            return byValue > 0 ? next : held;
        }
        int byReps = Integer.compare(orZero(next.reps()), orZero(held.reps()));
        if (byReps != 0) {
            return byReps > 0 ? next : held;
        }
        return orZero(next.weightKg()).compareTo(orZero(held.weightKg())) > 0 ? next : held;
    }

    private static int orZero(Integer value) {
        return value == null ? 0 : value;
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}

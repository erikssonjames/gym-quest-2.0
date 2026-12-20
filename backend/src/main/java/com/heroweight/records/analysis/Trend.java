package com.heroweight.records.analysis;

import com.heroweight.records.Measure;
import com.heroweight.records.rules.RecordRules;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Which way an exercise goes over a period: the straight line that lies closest to its sessions. It is
 * an estimate, so it always says how many sessions it is made of.
 *
 * @param measure what is followed: the estimated one-rep max, the reps or the hold
 * @param sessions how many sessions of the period have the measure
 * @param perMonth how much it rises in 30 days, in the measure's unit; null with too few sessions
 */
public record Trend(Measure measure, int sessions, Direction direction, BigDecimal perMonth) {

    public enum Direction {
        /** Too few sessions, or too close together, to say anything. */
        TOO_FEW,
        UP,
        /** It goes neither way by enough to speak of. */
        LEVEL,
        DOWN
    }

    /** What one session reached. */
    public record Point(UUID workoutId, LocalDate day, BigDecimal value) {}

    /**
     * Sessions went by without a new best.
     *
     * @param best what still stands, and when it was reached
     * @param sessions how many sessions came after it
     */
    public record Plateau(Measure measure, Point best, int sessions) {}

    private static final int MONTH = 30;

    /** @param points the earliest first */
    public static Trend of(Measure measure, List<Point> points, RecordRules.Analysis rules) {
        if (points.size() < rules.trendSessions()
                || ChronoUnit.DAYS.between(points.getFirst().day(), points.getLast().day()) < rules.trendDays()) {
            return new Trend(measure, points.size(), Direction.TOO_FEW, null);
        }
        LocalDate start = points.getFirst().day();
        double meanDay = points.stream()
                .mapToLong(point -> ChronoUnit.DAYS.between(start, point.day()))
                .average()
                .orElseThrow();
        double meanValue =
                points.stream().mapToDouble(point -> point.value().doubleValue()).average().orElseThrow();
        double together = 0;
        double spread = 0;
        for (Point point : points) {
            double day = ChronoUnit.DAYS.between(start, point.day()) - meanDay;
            together += day * (point.value().doubleValue() - meanValue);
            spread += day * day;
        }
        double perMonth = together / spread * MONTH;
        Direction direction = Math.abs(perMonth) < meanValue * rules.levelPercent() / 100
                ? Direction.LEVEL
                : perMonth > 0 ? Direction.UP : Direction.DOWN;
        return new Trend(
                measure, points.size(), direction, BigDecimal.valueOf(perMonth).setScale(1, RoundingMode.HALF_UP));
    }

    /**
     * The plateau the last of these sessions is on, if it is. Only sessions count towards it, over the
     * days between them: not training is a break and not a plateau.
     *
     * @param points every session there is, the earliest first
     */
    public static Optional<Plateau> plateau(Measure measure, List<Point> points, RecordRules.Analysis rules) {
        int best = -1;
        for (int i = 0; i < points.size(); i++) {
            if (best < 0 || points.get(i).value().compareTo(points.get(best).value()) > 0) {
                best = i;
            }
        }
        int since = points.size() - 1 - best;
        if (best < 0 || since < rules.plateauSessions()) {
            return Optional.empty();
        }
        long days = ChronoUnit.DAYS.between(
                points.get(best + 1).day(), points.getLast().day());
        return days < rules.plateauDays()
                ? Optional.empty()
                : Optional.of(new Plateau(measure, points.get(best), since));
    }
}

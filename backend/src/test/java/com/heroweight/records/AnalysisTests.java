package com.heroweight.records;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.heroweight.platform.ApiException;
import com.heroweight.records.analysis.Compared;
import com.heroweight.records.analysis.Load;
import com.heroweight.records.analysis.Metric;
import com.heroweight.records.analysis.MuscleWork;
import com.heroweight.records.analysis.MuscleWork.Contribution;
import com.heroweight.records.analysis.Period;
import com.heroweight.records.analysis.Trend;
import com.heroweight.records.analysis.Trend.Direction;
import com.heroweight.records.analysis.Trend.Point;
import com.heroweight.records.rules.RecordRules;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Exercises.Trains;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import com.heroweight.training.Muscle;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The numbers of the analysis, worked out by hand next to what the code makes of the same sets. */
class AnalysisTests {

    private static final RecordRules.Analysis RULES = new RecordRules.Analysis(90, 60, 4, 14, 1, 4, 21, 3660);

    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 2);
    private static final UUID BENCH = UUID.randomUUID();
    private static final UUID PUSHDOWN = UUID.randomUUID();
    private static final UUID PULL_UP = UUID.randomUUID();

    @Test
    void aPeriodIsComparedWithAsManyDaysBeforeIt() {
        Period week = new Period(MONDAY, MONDAY.plusDays(6));
        assertThat(week.days()).isEqualTo(7);
        assertThat(Period.baseline(week, null, null, 3660))
                .isEqualTo(new Period(LocalDate.of(2026, 10, 26), LocalDate.of(2026, 11, 1)));
        Period spring = new Period(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 30));
        assertThat(Period.baseline(week, spring.from(), spring.to(), 3660)).isEqualTo(spring);

        // Today is the last of the ninety days, so the first is 89 days ago.
        Period last = Period.last(90, MONDAY);
        assertThat(last.days()).isEqualTo(90);
        assertThat(last.contains(MONDAY.minusDays(89))).isTrue();
        assertThat(last.contains(MONDAY.minusDays(90))).isFalse();
        assertThat(last.contains(MONDAY)).isTrue();
        assertThat(last.contains(MONDAY.plusDays(1))).isFalse();
    }

    @Test
    void daysThatMakeNoPeriodAreRefused() {
        refused(() -> Period.asked(MONDAY, MONDAY.minusDays(1), 3660));
        refused(() -> Period.asked(MONDAY, MONDAY.plusDays(30), 30));
        refused(() -> Period.asked(LocalDate.MIN, MONDAY, 3660));
        refused(() -> Period.asked(MONDAY, LocalDate.MAX, 3660));
        refused(() -> Period.baseline(new Period(MONDAY, MONDAY), MONDAY, null, 3660));
        assertThat(Period.asked(MONDAY, MONDAY, 1).days()).isEqualTo(1);
    }

    @Test
    void aChangeFromNothingHasNoPercentAndWhatIsMissingIsNotZero() {
        Compared grown = compared("102", "95");
        assertThat(grown.change()).isEqualByComparingTo("7");
        assertThat(grown.percent()).isEqualByComparingTo("7.4");
        assertThat(compared("9", "12").percent()).isEqualByComparingTo("-25");

        // Nine sessions in thirty days after ten: 2.1 a week after 2.3, which is a tenth less and not 8.7%.
        Compared rate =
                Compared.rounded(Metric.SESSIONS_PER_WEEK, new BigDecimal("2.1"), new BigDecimal("2.3333333"), 1);
        assertThat(rate.before()).isEqualByComparingTo("2.3");
        assertThat(rate.change()).isEqualByComparingTo("-0.2");
        assertThat(rate.percent()).isEqualByComparingTo("-10");

        Compared fromNothing = compared("12", "0");
        assertThat(fromNothing.change()).isEqualByComparingTo("12");
        assertThat(fromNothing.percent()).isNull();
        assertThat(compared("0", "0").change()).isEqualByComparingTo("0");
        assertThat(compared("0", "0").percent()).isNull();

        assertThat(compared("100", null).change()).isNull();
        assertThat(compared("100", null).percent()).isNull();
        assertThat(compared(null, "100").change()).isNull();
    }

    @Test
    void warmUpsAreInTheVolumeButNotInTheAverage() {
        List<DoneSet> session = List.of(
                lift("20", 10), lift("59.9", 5), lift("60", 5), lift("100", 5), lift("90", 10), lift(null, 8));

        // 200 + 299.5 + 300 + 500 + 900
        assertThat(Load.of(session).volumeKg()).isEqualByComparingTo("2199.5");
        // From 60 kg up: (300 + 500 + 900) / 20
        assertThat(Load.ofWorkingSets(session, 60).averageKg()).isEqualByComparingTo("85");

        assertThat(Load.of(List.of(lift(null, 8))).volumeKg()).isEqualByComparingTo("0");
        assertThat(Load.ofWorkingSets(List.of(lift(null, 8)), 60).averageKg()).isNull();
        assertThat(Load.ofWorkingSets(List.of(), 60).averageKg()).isNull();
    }

    @Test
    void aTrendIsTheLineClosestToTheSessions() {
        // 1 kg a week is 30/7 kg in 30 days.
        assertTrend(Trend.of(Measure.ONE_REP_MAX, points(0, "95", 7, "96", 14, "97", 21, "98"), RULES), 4, Direction.UP, "4.3");
        // One bad day does not turn it around: (-2 × 100 - 101 + 103 + 2 × 104) / 10 is still 1 kg a week.
        assertTrend(
                Trend.of(Measure.ONE_REP_MAX, points(0, "100", 7, "101", 14, "90", 21, "103", 28, "104"), RULES),
                5,
                Direction.UP,
                "4.3");
        assertTrend(
                Trend.of(Measure.REPS, points(0, "12", 10, "11", 20, "10", 30, "9"), RULES), 4, Direction.DOWN, "-3");
        // Half a kilogram a month on a hundred is less than a percent.
        assertTrend(
                Trend.of(Measure.ONE_REP_MAX, points(0, "100", 10, "100", 20, "100", 60, "101"), RULES),
                4,
                Direction.LEVEL,
                "0.5");
    }

    @Test
    void tooFewSessionsSayNothing() {
        Trend few = Trend.of(Measure.ONE_REP_MAX, points(0, "60", 20, "80", 40, "100"), RULES);
        assertThat(few).isEqualTo(new Trend(Measure.ONE_REP_MAX, 3, Direction.TOO_FEW, null));
        // Enough of them, but within two weeks, or all on one day.
        assertThat(Trend.of(Measure.ONE_REP_MAX, points(0, "60", 2, "70", 5, "80", 13, "90"), RULES)
                        .direction())
                .isEqualTo(Direction.TOO_FEW);
        assertThat(Trend.of(Measure.ONE_REP_MAX, points(0, "60", 0, "70", 0, "80", 0, "90"), RULES)
                        .direction())
                .isEqualTo(Direction.TOO_FEW);
        assertThat(Trend.of(Measure.SECONDS, List.of(), RULES).sessions()).isZero();
    }

    @Test
    void aPlateauIsSessionsWithoutANewBestAndNotABreak() {
        List<Point> stuck = points(0, "95", 7, "100", 14, "99", 21, "100", 28, "98", 35, "100");
        Trend.Plateau plateau =
                Trend.plateau(Measure.ONE_REP_MAX, stuck, RULES).orElseThrow();
        assertThat(plateau.best()).isEqualTo(stuck.get(1));
        assertThat(plateau.sessions()).isEqualTo(4);

        // A new best ends it.
        assertThat(Trend.plateau(
                        Measure.ONE_REP_MAX,
                        points(0, "95", 7, "100", 14, "99", 21, "100", 28, "98", 35, "101"),
                        RULES))
                .isEmpty();
        // Two months off and one session since, or four within a few days of coming back, are none.
        assertThat(Trend.plateau(Measure.ONE_REP_MAX, points(0, "95", 7, "100", 70, "90"), RULES)).isEmpty();
        assertThat(Trend.plateau(
                        Measure.ONE_REP_MAX, points(0, "100", 70, "90", 72, "91", 75, "92", 80, "93"), RULES))
                .isEmpty();
        assertThat(Trend.plateau(Measure.ONE_REP_MAX, List.of(), RULES)).isEmpty();
    }

    @Test
    void aSetIsDirectForWhatTheExerciseIsDoneForAndIndirectForWhatWorksAlong() {
        Map<UUID, Trains> exercises = Map.of(
                BENCH,
                new Trains("Bench Press", ExerciseKind.WEIGHTS, List.of(Muscle.CHEST), List.of(Muscle.TRICEPS)),
                PUSHDOWN,
                new Trains("Triceps Pushdown", ExerciseKind.WEIGHTS, List.of(Muscle.TRICEPS), List.of()),
                PULL_UP,
                new Trains("Pull-Up", ExerciseKind.BODYWEIGHT, List.of(Muscle.LATS), List.of(Muscle.BICEPS)));
        List<List<DoneSet>> sessions = List.of(
                List.of(set(BENCH), set(BENCH), set(BENCH), set(PUSHDOWN), set(PUSHDOWN)),
                List.of(set(BENCH), set(PULL_UP)));

        MuscleWork triceps = MuscleWork.of(Muscle.TRICEPS, sessions, exercises);
        assertThat(triceps.directSets()).isEqualTo(2);
        assertThat(triceps.indirectSets()).isEqualTo(4);
        // The second session has none that is done for them.
        assertThat(triceps.sessions()).isEqualTo(1);
        assertThat(triceps.exercises())
                .containsExactly(
                        new Contribution(PUSHDOWN, "Triceps Pushdown", true, 2),
                        new Contribution(BENCH, "Bench Press", false, 4));

        MuscleWork chest = MuscleWork.of(Muscle.CHEST, sessions, exercises);
        assertThat(chest.directSets()).isEqualTo(4);
        assertThat(chest.sessions()).isEqualTo(2);
        assertThat(MuscleWork.of(Muscle.CALVES, sessions, exercises))
                .isEqualTo(new MuscleWork(Muscle.CALVES, 0, 0, 0, List.of()));
    }

    private static void refused(org.assertj.core.api.ThrowableAssert.ThrowingCallable asked) {
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(asked)
                .satisfies(refused -> assertThat(refused.code()).isEqualTo("period_invalid"));
    }

    private static void assertTrend(Trend trend, int sessions, Direction direction, String perMonth) {
        assertThat(trend.sessions()).isEqualTo(sessions);
        assertThat(trend.direction()).isEqualTo(direction);
        assertThat(trend.perMonth()).isEqualByComparingTo(perMonth);
    }

    private static Compared compared(String value, String before) {
        return new Compared(
                Metric.ONE_REP_MAX,
                value == null ? null : new BigDecimal(value),
                before == null ? null : new BigDecimal(before));
    }

    /** Sessions as pairs of a day, counted from a Monday, and what was reached on it. */
    private static List<Point> points(Object... daysAndValues) {
        List<Point> points = new ArrayList<>();
        for (int i = 0; i < daysAndValues.length; i += 2) {
            points.add(new Point(
                    UUID.randomUUID(),
                    MONDAY.plusDays((Integer) daysAndValues[i]),
                    new BigDecimal((String) daysAndValues[i + 1])));
        }
        return points;
    }

    private static DoneSet lift(String weightKg, int reps) {
        return new DoneSet(null, BENCH, reps, weightKg == null ? null : new BigDecimal(weightKg), null);
    }

    private static DoneSet set(UUID exerciseId) {
        return new DoneSet(null, exerciseId, 8, BigDecimal.TEN, null);
    }
}

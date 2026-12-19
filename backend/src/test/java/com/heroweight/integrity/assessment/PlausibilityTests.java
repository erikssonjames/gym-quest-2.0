package com.heroweight.integrity.assessment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.heroweight.integrity.Logging;
import com.heroweight.integrity.assessment.Plausibility.Baseline;
import com.heroweight.integrity.assessment.Plausibility.Finding;
import com.heroweight.integrity.assessment.Plausibility.History;
import com.heroweight.integrity.assessment.Plausibility.Result;
import com.heroweight.integrity.assessment.WorkoutAssessmentRepository.Tally;
import com.heroweight.integrity.rules.IntegrityRules;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.LoggedSet;
import com.heroweight.training.Skill;
import com.heroweight.training.WorkoutFinished;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The plausibility rules and the trust score, as arithmetic. No service is started. */
class PlausibilityTests {

    private static final IntegrityRules RULES = new IntegrityRules(
            new IntegrityRules.Timing(5, 20, 48, 7, 5),
            new IntegrityRules.Baseline(84, 2, 12),
            new IntegrityRules.LoadJump(1.3, 1.75, 20),
            new IntegrityRules.VolumeSpike(5, 3.0, 5_000),
            new IntegrityRules.Trust(50, 1, -5, -15, 10, -25, 30));

    private static final Instant START = Instant.parse("2026-11-28T17:00:00Z");
    private static final Instant END = START.plusSeconds(3600);

    private static final UUID BENCH = UUID.randomUUID();
    private static final UUID CURL = UUID.randomUUID();
    private static final UUID PLANK = UUID.randomUUID();

    /** A player nothing is known of, with the trust everybody starts with. */
    private static final History NEW_PLAYER = History.none(50);

    @Test
    void aWorkoutLoggedAsItHappensAndReceivedAtOnceIsLiveAndClear() {
        Result result = assess(workout(END, spaced(120, bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8))), NEW_PLAYER);

        assertThat(result.logging()).isEqualTo(Logging.LIVE);
        assertThat(result.occurredAt()).isEqualTo(END);
        assertThat(result.findings()).isEmpty();
        assertThat(result.severity()).isNull();
        assertThat(result.held()).isFalse();
        assertThat(result.volumeKg()).isEqualByComparingTo("2400");
    }

    @Test
    void setsLoggedFasterThanSetsCanBeDoneWereTypedInAfterwards() {
        // Five sets, two seconds apart.
        Result typed = assess(workout(END, spaced(2, bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8))), NEW_PLAYER);
        assertThat(typed.logging()).isEqualTo(Logging.AFTERWARDS);
        assertThat(rules(typed)).containsExactly(FlagRule.HURRIED);
        assertThat(typed.severity()).isEqualTo(Severity.INFO);
        assertThat(typed.held()).isFalse();

        // A few sets are too few to judge by.
        assertThat(assess(workout(END, spaced(2, bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8))), NEW_PLAYER)
                        .logging())
                .isEqualTo(Logging.LIVE);

        // Logging two sets together now and then is not typing in a workout: the median gap decides.
        List<LoggedSet> pairs = List.of(
                at(0, bench(60, 8)), at(5, bench(60, 8)), at(180, bench(60, 8)), at(185, bench(60, 8)),
                at(360, bench(60, 8)), at(540, bench(60, 8)), at(720, bench(60, 8)));
        assertThat(assess(workout(END, pairs), NEW_PLAYER).logging()).isEqualTo(Logging.LIVE);
    }

    @Test
    void aWorkoutThatArrivesLateCountsForLessAndThenForNothing() {
        List<LoggedSet> sets = spaced(120, bench(60, 8), bench(60, 8));

        // A phone that was offline for a day is still on time.
        assertThat(assess(workout(END, END.plus(Duration.ofHours(47)), sets), NEW_PLAYER).logging())
                .isEqualTo(Logging.LIVE);

        Result late = assess(workout(END, END.plus(Duration.ofHours(49)), sets), NEW_PLAYER);
        assertThat(late.logging()).isEqualTo(Logging.AFTERWARDS);
        assertThat(rules(late)).containsExactly(FlagRule.LATE);
        assertThat(late.occurredAt()).isEqualTo(END);

        Result tooLate = assess(workout(END, END.plus(Duration.ofDays(8)), sets), NEW_PLAYER);
        assertThat(tooLate.logging()).isEqualTo(Logging.TOO_LATE);
        assertThat(rules(tooLate)).containsExactly(FlagRule.TOO_LATE);
        assertThat(tooLate.held()).isFalse();
    }

    @Test
    void aWorkoutFromTheFutureCountsForTheDayItArrived() {
        List<LoggedSet> sets = spaced(120, bench(60, 8), bench(60, 8));
        Instant received = END.minus(Duration.ofDays(3));

        Result ahead = assess(workout(END, received, sets), NEW_PLAYER);
        assertThat(rules(ahead)).containsExactly(FlagRule.CLOCK_AHEAD);
        assertThat(ahead.occurredAt()).isEqualTo(received);
        assertThat(ahead.logging()).isEqualTo(Logging.LIVE);

        // A clock that is a few minutes off is nothing to mention.
        Result nearly = assess(workout(END, END.minusSeconds(120), sets), NEW_PLAYER);
        assertThat(nearly.findings()).isEmpty();
        assertThat(nearly.occurredAt()).isEqualTo(END);
    }

    @Test
    void setsAreMeasuredAgainstThePlayersOwnBaseline() {
        // The best so far: 100 kg for 8, which works out at 126.67 kg for one rep.
        History history = new History(Map.of(BENCH, new Baseline(126.67, 3)), 0, 3, 50);

        Result result = assess(
                workout(END, spaced(120, bench(50, 5), bench(100, 8), bench(0, 10), curl(20, 10), plank(60))), history);

        assertThat(result.sets().get(0).relativeLoad()).isCloseTo(50 * (1 + 5 / 30.0) / 126.67, within(0.001));
        assertThat(result.sets().get(1).relativeLoad()).isCloseTo(1.0, within(0.001));
        assertThat(result.sets().get(2).relativeLoad()).isZero();
        // No baseline for an exercise the player has not done before, nor for one without a weight.
        assertThat(result.sets().get(3).relativeLoad()).isNull();
        assertThat(result.sets().get(4).relativeLoad()).isNull();
        assertThat(result.findings()).isEmpty();

        // What goes into the history is the heaviest set of each exercise with a weight.
        assertThat(result.bestLoads()).containsOnlyKeys(BENCH, CURL);
        assertThat(result.bestLoads().get(BENCH)).isCloseTo(126.67, within(0.01));
        assertThat(result.bestLoads().get(CURL)).isCloseTo(26.67, within(0.01));

        // Very long sets count as twelve reps: a hundred reps do not make a set a hundred times heavier.
        Result marathon = assess(workout(END, spaced(120, bench(60, 100))), NEW_PLAYER);
        assertThat(marathon.bestLoads().get(BENCH)).isCloseTo(60 * 1.4, within(0.01));
    }

    @Test
    void anExerciseHasNoBaselineUntilItWasDoneOftenEnough() {
        History once = new History(Map.of(BENCH, new Baseline(100, 1)), 0, 1, 50);

        Result result = assess(workout(END, spaced(120, bench(300, 5))), once);

        assertThat(result.sets().getFirst().relativeLoad()).isNull();
        assertThat(result.findings()).isEmpty();
    }

    @Test
    void aSetFarAboveTheBaselineIsFlaggedAndAboveThatHeld() {
        History history = new History(Map.of(BENCH, new Baseline(100, 4), CURL, new Baseline(10, 4)), 0, 4, 50);

        // 30% more is a good day.
        assertThat(assess(workout(END, spaced(120, bench(100, 9))), history).findings()).isEmpty();

        // 110 kg for 8 works out at 139 kg: unusual, and paid all the same.
        Result warned = assess(workout(END, spaced(120, bench(110, 8))), history);
        assertThat(rules(warned)).containsExactly(FlagRule.LOAD_JUMP);
        assertThat(warned.severity()).isEqualTo(Severity.WARNING);
        assertThat(warned.held()).isFalse();

        // 150 kg for 8 works out at 190 kg, nearly twice the best so far.
        Result held = assess(workout(END, spaced(120, bench(60, 8), bench(150, 8))), history);
        assertThat(held.severity()).isEqualTo(Severity.SEVERE);
        assertThat(held.held()).isTrue();
        assertThat(held.findings().getFirst().message())
                .isEqualTo("Bench Press: 150 kg × 8 works out at 190 kg for one rep. "
                        + "The best of the earlier sessions works out at 100 kg.");

        // Small weights double easily. A jump of a few kilos is never flagged.
        assertThat(assess(workout(END, spaced(120, curl(20, 8))), history).findings()).isEmpty();
    }

    @Test
    void aWarningHoldsTheXpOfAPlayerWithLittleTrust() {
        Map<UUID, Baseline> baselines = Map.of(BENCH, new Baseline(100, 4));
        List<LoggedSet> sets = spaced(120, bench(110, 8));

        assertThat(assess(workout(END, sets), new History(baselines, 0, 4, 30)).held()).isFalse();
        assertThat(assess(workout(END, sets), new History(baselines, 0, 4, 29)).held()).isTrue();

        // A workout that pays nothing has nothing to hold.
        Result tooLate = assess(workout(END, END.plus(Duration.ofDays(30)), sets), new History(baselines, 0, 4, 0));
        assertThat(tooLate.held()).isFalse();
        assertThat(rules(tooLate)).containsExactly(FlagRule.TOO_LATE, FlagRule.LOAD_JUMP);
    }

    @Test
    void farMoreVolumeThanEverBeforeIsFlagged() {
        // 20 sets of 100 kg for 10: 20,000 kg.
        List<LoggedSet> sets = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            sets.add(at(i * 120, new LoggedSet(UUID.randomUUID(), "Leg Press", ExerciseKind.WEIGHTS, Skill.LEGS, 10, BigDecimal.valueOf(100), null, null)));
        }

        Result spike = assess(workout(END, sets), new History(Map.of(), 6_000, 5, 50));
        assertThat(rules(spike)).containsExactly(FlagRule.VOLUME_SPIKE);
        assertThat(spike.severity()).isEqualTo(Severity.WARNING);
        assertThat(spike.findings().getFirst().message())
                .isEqualTo("20,000 kg lifted in one session is more than 3 times the biggest session before (6,000 kg).");

        // Not against a biggest session of 7,000 kg, and not while only a few workouts are known.
        assertThat(assess(workout(END, sets), new History(Map.of(), 7_000, 5, 50)).findings()).isEmpty();
        assertThat(assess(workout(END, sets), new History(Map.of(), 6_000, 4, 50)).findings()).isEmpty();
    }

    @Test
    void trustFollowsHowAPlayersWorkoutsFared() {
        IntegrityRules.Trust trust = RULES.trust();

        assertThat(Trust.score(trust, List.of())).isEqualTo(50);
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.CLEAR, null, 12L)))).isEqualTo(62);
        // A note says nothing against the player; a warning does.
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.FLAGGED, Severity.INFO, 3L))))
                .isEqualTo(53);
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.FLAGGED, Severity.WARNING, 3L))))
                .isEqualTo(35);
        // A hold costs trust while it is open, gives some back when it is approved, and more when it is not.
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.HELD, Severity.SEVERE, 1L))))
                .isEqualTo(35);
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.APPROVED, Severity.SEVERE, 1L))))
                .isEqualTo(60);
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.REJECTED, Severity.SEVERE, 1L))))
                .isEqualTo(25);
        // It stays between 0 and 100.
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.REJECTED, Severity.SEVERE, 9L))))
                .isZero();
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.CLEAR, null, 900L)))).isEqualTo(100);
        assertThat(Trust.score(trust, List.of(new Tally(AssessmentStatus.UNSEEN, null, 5L)))).isEqualTo(50);
    }

    private static Result assess(WorkoutFinished workout, History history) {
        return Plausibility.assess(RULES, workout, history);
    }

    private static List<FlagRule> rules(Result result) {
        return result.findings().stream().map(Finding::rule).toList();
    }

    /** A workout that the backend heard of the moment it ended. */
    private static WorkoutFinished workout(Instant finishedAt, List<LoggedSet> sets) {
        return workout(finishedAt, finishedAt, sets);
    }

    private static WorkoutFinished workout(Instant finishedAt, Instant receivedAt, List<LoggedSet> sets) {
        return new WorkoutFinished(UUID.randomUUID(), UUID.randomUUID(), START, finishedAt, receivedAt, sets);
    }

    /** These sets, done this many seconds apart. */
    private static List<LoggedSet> spaced(int seconds, LoggedSet... sets) {
        List<LoggedSet> timed = new ArrayList<>();
        for (int i = 0; i < sets.length; i++) {
            timed.add(at(i * seconds, sets[i]));
        }
        return timed;
    }

    private static LoggedSet at(int secondsIn, LoggedSet set) {
        return new LoggedSet(
                set.exerciseId(),
                set.exerciseName(),
                set.kind(),
                set.skill(),
                set.reps(),
                set.weightKg(),
                set.durationSeconds(),
                START.plusSeconds(secondsIn));
    }

    private static LoggedSet bench(double weightKg, int reps) {
        return new LoggedSet(BENCH, "Bench Press", ExerciseKind.WEIGHTS, Skill.PUSH, reps, BigDecimal.valueOf(weightKg), null, null);
    }

    private static LoggedSet curl(double weightKg, int reps) {
        return new LoggedSet(CURL, "Dumbbell Curl", ExerciseKind.WEIGHTS, Skill.PULL, reps, BigDecimal.valueOf(weightKg), null, null);
    }

    private static LoggedSet plank(int seconds) {
        return new LoggedSet(PLANK, "Plank", ExerciseKind.HOLD, Skill.CORE, null, null, seconds, null);
    }
}

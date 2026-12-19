package com.heroweight.progression;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.heroweight.integrity.AssessedSet;
import com.heroweight.integrity.Logging;
import com.heroweight.progression.rules.DayLimit;
import com.heroweight.progression.rules.LevelCurve;
import com.heroweight.progression.rules.Rules;
import com.heroweight.progression.rules.WorkoutScoring;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Skill;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The arithmetic of the game: the level curve, what a workout earns and what a day pays. No service is started. */
class ProgressionRulesTests {

    private static final Rules.WorkoutXp WORKOUT = new Rules.WorkoutXp(
            100,
            6,
            30,
            0.25,
            new Rules.Effort(0.6, 0.25),
            0.5,
            List.of(new Rules.Tier(6, 1.0), new Rules.Tier(4, 0.5)),
            List.of(new Rules.Tier(30, 1.0), new Rules.Tier(15, 0.5)));

    private static final Rules.Day DAY =
            new Rules.Day(List.of(new Rules.XpTier(3_000, 1.0), new Rules.XpTier(3_000, 0.5)));

    private static final UUID BENCH = UUID.randomUUID();
    private static final UUID ROW = UUID.randomUUID();
    private static final UUID PLANK = UUID.randomUUID();

    @Test
    void withRuneScapesConstantsTheCurveIsRuneScapes() {
        LevelCurve curve = new LevelCurve(new Rules.Curve(300, 7, 4));

        assertThat(curve.xpFor(1)).isZero();
        assertThat(curve.xpFor(2)).isEqualTo(83);
        assertThat(curve.xpFor(10)).isEqualTo(1_154);
        assertThat(curve.xpFor(92)).isEqualTo(6_517_253);
        assertThat(curve.xpFor(99)).isEqualTo(13_034_431);
        // It does not stop at 99.
        assertThat(curve.xpFor(120)).isEqualTo(104_273_167);
    }

    @Test
    void aLevelBeginsExactlyAtItsXp() {
        LevelCurve curve = new LevelCurve(new Rules.Curve(300, 7, 4));

        assertThat(curve.levelAt(0)).isEqualTo(1);
        assertThat(curve.levelAt(82)).isEqualTo(1);
        assertThat(curve.levelAt(83)).isEqualTo(2);
        assertThat(curve.levelAt(13_034_430)).isEqualTo(98);
        assertThat(curve.levelAt(13_034_431)).isEqualTo(99);
        // XP can never be negative, but a level always exists.
        assertThat(curve.levelAt(-5)).isEqualTo(1);

        assertThat(curve.standing(100)).isEqualTo(new LevelCurve.Standing(2, 17, 174 - 83));
        // More XP than anyone will earn still has a level.
        assertThat(curve.standing(Long.MAX_VALUE).level()).isGreaterThan(300);
    }

    @Test
    void constantsThatMakeALevelFreeAreRefused() {
        assertThatThrownBy(() -> new LevelCurve(new Rules.Curve(0.5, 7, 1000)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rules.Curve(300, 0, 4)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aSetPaysForItsLengthAndNotForItsWeight() {
        // Six reps or more is a full set, however much is on the bar.
        assertThat(score(reps(BENCH, Skill.PUSH, 6))).containsExactly(Map.entry(Skill.PUSH, 100L));
        assertThat(score(reps(BENCH, Skill.PUSH, 20))).containsExactly(Map.entry(Skill.PUSH, 100L));
        // Fewer reps pay their share, and never less than a quarter.
        assertThat(score(reps(BENCH, Skill.PUSH, 3))).containsExactly(Map.entry(Skill.PUSH, 50L));
        assertThat(score(reps(BENCH, Skill.PUSH, 1))).containsExactly(Map.entry(Skill.PUSH, 25L));
        // A hold is measured in seconds.
        assertThat(score(hold(PLANK, 45))).containsExactly(Map.entry(Skill.CORE, 100L));
        assertThat(score(hold(PLANK, 15))).containsExactly(Map.entry(Skill.CORE, 50L));
    }

    @Test
    void aSetFarBelowThePlayersOwnBaselinePaysLess() {
        // From 60% of the baseline a set is a working set, and one above the baseline pays no more.
        assertThat(score(lifted(BENCH, 8, 0.6))).containsExactly(Map.entry(Skill.PUSH, 100L));
        assertThat(score(lifted(BENCH, 8, 1.0))).containsExactly(Map.entry(Skill.PUSH, 100L));
        assertThat(score(lifted(BENCH, 8, 2.5))).containsExactly(Map.entry(Skill.PUSH, 100L));
        // Below that it pays in proportion, and never less than a quarter.
        assertThat(score(lifted(BENCH, 8, 0.3))).containsExactly(Map.entry(Skill.PUSH, 50L));
        assertThat(score(lifted(BENCH, 8, 0.0))).containsExactly(Map.entry(Skill.PUSH, 25L));
        // A short set that is also light loses to both.
        assertThat(score(lifted(BENCH, 3, 0.3))).containsExactly(Map.entry(Skill.PUSH, 25L));
        // Without a baseline there is nothing to compare with.
        assertThat(score(reps(BENCH, Skill.PUSH, 8))).containsExactly(Map.entry(Skill.PUSH, 100L));
    }

    @Test
    void aWorkoutLoggedAfterwardsKeepsHalfAndOneThatCameTooLateNothing() {
        List<AssessedSet> sets = List.of(reps(BENCH, Skill.PUSH, 8), reps(ROW, Skill.PULL, 3), hold(PLANK, 60));

        assertThat(WorkoutScoring.score(WORKOUT, Logging.LIVE, sets))
                .containsOnly(Map.entry(Skill.PUSH, 100L), Map.entry(Skill.PULL, 50L), Map.entry(Skill.CORE, 100L));
        assertThat(WorkoutScoring.score(WORKOUT, Logging.AFTERWARDS, sets))
                .containsOnly(Map.entry(Skill.PUSH, 50L), Map.entry(Skill.PULL, 25L), Map.entry(Skill.CORE, 50L));
        assertThat(WorkoutScoring.score(WORKOUT, Logging.TOO_LATE, sets)).isEmpty();
    }

    @Test
    void aDayOfWorkoutsPaysLessAndThenNothing() {
        // The first 3,000 XP of a day in full.
        assertThat(DayLimit.payable(DAY, 0, 1_800)).isEqualTo(1_800);
        assertThat(DayLimit.payable(DAY, 1_800, 1_200)).isEqualTo(1_200);
        // A workout that crosses into the second stretch is paid for each part at its own share.
        assertThat(DayLimit.payable(DAY, 1_800, 1_800)).isEqualTo(1_200 + 300);
        assertThat(DayLimit.payable(DAY, 3_600, 1_800)).isEqualTo(900);
        // Beyond the last stretch nothing.
        assertThat(DayLimit.payable(DAY, 5_400, 1_800)).isEqualTo(300);
        assertThat(DayLimit.payable(DAY, 7_200, 1_800)).isZero();
        assertThat(DayLimit.payable(DAY, 0, 0)).isZero();

        // What a day pays depends on what was earned in it, not on how that was split into workouts.
        assertThat(DayLimit.payable(DAY, 0, 9_000)).isEqualTo(4_500);
        assertThat(DayLimit.cap(DAY)).isEqualTo(4_500);
    }

    @Test
    void xpIsAddedUpPerSkill() {
        assertThat(score(reps(BENCH, Skill.PUSH, 8), reps(ROW, Skill.PULL, 8), reps(BENCH, Skill.PUSH, 3), hold(PLANK, 60)))
                .containsOnly(Map.entry(Skill.PUSH, 150L), Map.entry(Skill.PULL, 100L), Map.entry(Skill.CORE, 100L));
        assertThat(score()).isEmpty();
    }

    @Test
    void manySetsOfOneExercisePayLessAndThenNothing() {
        List<AssessedSet> sets = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            sets.add(reps(BENCH, Skill.PUSH, 8));
        }
        // Six in full, four at half, two for nothing.
        assertThat(WorkoutScoring.score(WORKOUT, Logging.LIVE, sets)).containsExactly(Map.entry(Skill.PUSH, 800L));

        // Another exercise starts its own count.
        sets.add(reps(ROW, Skill.PULL, 8));
        assertThat(WorkoutScoring.score(WORKOUT, Logging.LIVE, sets)).containsEntry(Skill.PULL, 100L);
    }

    @Test
    void aVeryLongWorkoutPaysLessAndThenNothing() {
        List<AssessedSet> sets = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            // A new exercise every time, so only the length of the workout counts.
            sets.add(reps(UUID.randomUUID(), Skill.LEGS, 8));
        }
        // Thirty in full, fifteen at half, five for nothing.
        assertThat(WorkoutScoring.score(WORKOUT, Logging.LIVE, sets)).containsExactly(Map.entry(Skill.LEGS, 3_750L));
    }

    @Test
    void ranksAreFoundByLevel() {
        Rules rules = new Rules(
                new Rules.Curve(300, 7, 4),
                new Rules.Curve(300, 7, 4),
                WORKOUT,
                DAY,
                List.of(new Rules.Rank("novice", "Novice", 1), new Rules.Rank("bronze", "Bronze", 10)));

        assertThat(rules.rankAt(1).id()).isEqualTo("novice");
        assertThat(rules.rankAt(9).id()).isEqualTo("novice");
        assertThat(rules.rankAfter(9).id()).isEqualTo("bronze");
        assertThat(rules.rankAt(10).id()).isEqualTo("bronze");
        assertThat(rules.rankAt(500).id()).isEqualTo("bronze");
        assertThat(rules.rankAfter(10)).isNull();

        assertThatThrownBy(() -> new Rules(
                        rules.overallCurve(), rules.skillCurve(), WORKOUT, DAY, List.of(new Rules.Rank("gold", "Gold", 50))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rulesWithAMisspeltNameAreRefused() {
        assertThatThrownBy(() -> Rules.fromJson("{\"overalCurve\": {\"base\": 300, \"doublingLevels\": 7, \"divisor\": 4}}"))
                .isInstanceOf(RuntimeException.class);
    }

    private static Map<Skill, Long> score(AssessedSet... sets) {
        return WorkoutScoring.score(WORKOUT, Logging.LIVE, List.of(sets));
    }

    /** A set of an exercise the player has no baseline for. */
    private static AssessedSet reps(UUID exercise, Skill skill, int reps) {
        return new AssessedSet(exercise, ExerciseKind.WEIGHTS, skill, reps, null, null);
    }

    /** A set at this share of the player's own baseline. */
    private static AssessedSet lifted(UUID exercise, int reps, double relativeLoad) {
        return new AssessedSet(exercise, ExerciseKind.WEIGHTS, Skill.PUSH, reps, null, relativeLoad);
    }

    private static AssessedSet hold(UUID exercise, int seconds) {
        return new AssessedSet(exercise, ExerciseKind.HOLD, Skill.CORE, null, seconds, null);
    }
}

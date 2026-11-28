package com.gymquest.progression;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gymquest.progression.rules.LevelCurve;
import com.gymquest.progression.rules.Rules;
import com.gymquest.progression.rules.WorkoutScoring;
import com.gymquest.training.ExerciseKind;
import com.gymquest.training.LoggedSet;
import com.gymquest.training.Skill;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The arithmetic of the game: the level curve and what a workout pays. No service is started. */
class ProgressionRulesTests {

    private static final Rules.WorkoutXp WORKOUT = new Rules.WorkoutXp(
            100,
            6,
            30,
            0.25,
            List.of(new Rules.Tier(6, 1.0), new Rules.Tier(4, 0.5)),
            List.of(new Rules.Tier(30, 1.0), new Rules.Tier(15, 0.5)));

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
    void xpIsAddedUpPerSkill() {
        assertThat(score(reps(BENCH, Skill.PUSH, 8), reps(ROW, Skill.PULL, 8), reps(BENCH, Skill.PUSH, 3), hold(PLANK, 60)))
                .containsOnly(Map.entry(Skill.PUSH, 150L), Map.entry(Skill.PULL, 100L), Map.entry(Skill.CORE, 100L));
        assertThat(score()).isEmpty();
    }

    @Test
    void manySetsOfOneExercisePayLessAndThenNothing() {
        List<LoggedSet> sets = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            sets.add(reps(BENCH, Skill.PUSH, 8));
        }
        // Six in full, four at half, two for nothing.
        assertThat(WorkoutScoring.score(WORKOUT, sets)).containsExactly(Map.entry(Skill.PUSH, 800L));

        // Another exercise starts its own count.
        sets.add(reps(ROW, Skill.PULL, 8));
        assertThat(WorkoutScoring.score(WORKOUT, sets)).containsEntry(Skill.PULL, 100L);
    }

    @Test
    void aVeryLongWorkoutPaysLessAndThenNothing() {
        List<LoggedSet> sets = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            // A new exercise every time, so only the length of the workout counts.
            sets.add(reps(UUID.randomUUID(), Skill.LEGS, 8));
        }
        // Thirty in full, fifteen at half, five for nothing.
        assertThat(WorkoutScoring.score(WORKOUT, sets)).containsExactly(Map.entry(Skill.LEGS, 3_750L));
    }

    @Test
    void ranksAreFoundByLevel() {
        Rules rules = new Rules(
                new Rules.Curve(300, 7, 4),
                new Rules.Curve(300, 7, 4),
                WORKOUT,
                List.of(new Rules.Rank("novice", "Novice", 1), new Rules.Rank("bronze", "Bronze", 10)));

        assertThat(rules.rankAt(1).id()).isEqualTo("novice");
        assertThat(rules.rankAt(9).id()).isEqualTo("novice");
        assertThat(rules.rankAfter(9).id()).isEqualTo("bronze");
        assertThat(rules.rankAt(10).id()).isEqualTo("bronze");
        assertThat(rules.rankAt(500).id()).isEqualTo("bronze");
        assertThat(rules.rankAfter(10)).isNull();

        assertThatThrownBy(() -> new Rules(rules.overallCurve(), rules.skillCurve(), WORKOUT, List.of(new Rules.Rank("gold", "Gold", 50))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rulesWithAMisspeltNameAreRefused() {
        assertThatThrownBy(() -> Rules.fromJson("{\"overalCurve\": {\"base\": 300, \"doublingLevels\": 7, \"divisor\": 4}}"))
                .isInstanceOf(RuntimeException.class);
    }

    private static Map<Skill, Long> score(LoggedSet... sets) {
        return WorkoutScoring.score(WORKOUT, List.of(sets));
    }

    private static LoggedSet reps(UUID exercise, Skill skill, int reps) {
        return new LoggedSet(exercise, ExerciseKind.WEIGHTS, skill, reps, null, null);
    }

    private static LoggedSet hold(UUID exercise, int seconds) {
        return new LoggedSet(exercise, ExerciseKind.HOLD, Skill.CORE, null, null, seconds);
    }
}

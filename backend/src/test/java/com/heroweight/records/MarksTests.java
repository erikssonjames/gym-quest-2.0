package com.heroweight.records;

import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.records.personal.Mark;
import com.heroweight.records.personal.Marks;
import com.heroweight.records.rules.RecordRules;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.LoggedSet;
import com.heroweight.training.Skill;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What the sets of one workout come to: the best set of each exercise by every measure it has. */
class MarksTests {

    private static final RecordRules RULES = RecordRules.fromJson("""
            {"estimate": {"maxReps": 12}, "board": {"size": 50}}
            """);

    private static final UUID BENCH = UUID.randomUUID();
    private static final UUID PULL_UP = UUID.randomUUID();
    private static final UUID PLANK = UUID.randomUUID();

    @Test
    void aLiftHasItsHeaviestSetAndTheBestEstimate() {
        List<Mark> marks = Marks.of(List.of(lift(60, 10), lift(65, 5), lift(65, 3), lift(40, 20)), RULES);

        assertThat(marks).extracting(Mark::measure).containsExactly(Measure.WEIGHT, Measure.ONE_REP_MAX);
        // The heaviest, and of two as heavy the one with more reps.
        assertThat(marks.get(0).value()).isEqualByComparingTo("65");
        assertThat(marks.get(0).reps()).isEqualTo(5);
        // 60 kg ten times says more than 65 kg five times: 60 * 40/30 against 65 * 35/30.
        assertThat(marks.get(1).value()).isEqualByComparingTo("80.0");
        assertThat(marks.get(1).weightKg()).isEqualByComparingTo("60");
        assertThat(marks.get(1).reps()).isEqualTo(10);
    }

    @Test
    void anEstimateIsOnlyMadeOfShortSets() {
        assertThat(Marks.oneRepMax(new BigDecimal("100"), 1, RULES)).hasValue(new BigDecimal("100"));
        assertThat(Marks.oneRepMax(new BigDecimal("100"), 3, RULES).orElseThrow()).isEqualByComparingTo("110.0");
        assertThat(Marks.oneRepMax(new BigDecimal("62.5"), 7, RULES).orElseThrow()).isEqualByComparingTo("77.1");
        assertThat(Marks.oneRepMax(new BigDecimal("100"), 12, RULES)).isPresent();
        assertThat(Marks.oneRepMax(new BigDecimal("100"), 13, RULES)).isEmpty();

        // Twenty reps are a set, and its weight can be a record, but they say nothing about one rep.
        assertThat(Marks.of(List.of(lift(40, 20)), RULES)).extracting(Mark::measure).containsExactly(Measure.WEIGHT);
    }

    @Test
    void aBodyweightExerciseCountsRepsAndTheWeightAdded() {
        List<Mark> plain = Marks.of(List.of(pullUps(8, null), pullUps(12, null), pullUps(10, null)), RULES);
        assertThat(plain).extracting(Mark::measure).containsExactly(Measure.REPS);
        assertThat(plain.get(0).value()).isEqualByComparingTo("12");

        List<Mark> weighted = Marks.of(List.of(pullUps(12, null), pullUps(5, "20"), pullUps(3, "25")), RULES);
        assertThat(weighted).extracting(Mark::measure).containsExactly(Measure.WEIGHT, Measure.REPS);
        assertThat(weighted.get(0).value()).isEqualByComparingTo("25");
        assertThat(weighted.get(0).reps()).isEqualTo(3);
        assertThat(weighted.get(1).value()).isEqualByComparingTo("12");
        assertThat(weighted.get(1).weightKg()).isNull();
    }

    @Test
    void aHoldCountsSeconds() {
        List<Mark> marks = Marks.of(List.of(plank(60), plank(95), plank(40)), RULES);

        assertThat(marks).hasSize(1);
        assertThat(marks.get(0).measure()).isEqualTo(Measure.SECONDS);
        assertThat(marks.get(0).value()).isEqualByComparingTo("95");
        assertThat(marks.get(0).seconds()).isEqualTo(95);
        assertThat(marks.get(0).reps()).isNull();
    }

    @Test
    void exercisesStayInTheOrderTheyCameUp() {
        List<Mark> marks = Marks.of(List.of(plank(60), lift(60, 5), pullUps(8, null), lift(70, 2), plank(30)), RULES);

        assertThat(marks).extracting(Mark::exerciseId).containsExactly(PLANK, BENCH, BENCH, PULL_UP);
        assertThat(marks.get(1).value()).isEqualByComparingTo("70");
    }

    @Test
    void aSetThatRecordsNothingGivesNoMark() {
        assertThat(Marks.of(List.of(lift(60, 0), plank(0)), RULES)).isEmpty();
        assertThat(Marks.of(List.of(), RULES)).isEmpty();
    }

    private static LoggedSet lift(double weightKg, int reps) {
        return new LoggedSet(
                BENCH, "Bench Press", ExerciseKind.WEIGHTS, Skill.PUSH, reps, BigDecimal.valueOf(weightKg), null, Instant.now());
    }

    private static LoggedSet pullUps(int reps, String addedKg) {
        return new LoggedSet(
                PULL_UP,
                "Pull-Up",
                ExerciseKind.BODYWEIGHT,
                Skill.PULL,
                reps,
                addedKg == null ? null : new BigDecimal(addedKg),
                null,
                Instant.now());
    }

    private static LoggedSet plank(int seconds) {
        return new LoggedSet(PLANK, "Plank", ExerciseKind.HOLD, Skill.CORE, null, null, seconds, Instant.now());
    }
}

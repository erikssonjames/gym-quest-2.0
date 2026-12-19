package com.heroweight.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.heroweight.quests.catalog.Metric;
import com.heroweight.quests.catalog.Periods;
import com.heroweight.quests.catalog.QuestKind;
import com.heroweight.quests.play.Done;
import com.heroweight.quests.play.Streaks;
import com.heroweight.quests.play.Tally;
import com.heroweight.quests.rules.QuestRules;
import com.heroweight.training.Skill;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The arithmetic of quests: what a metric adds up to, what a week is, and what a streak is. No service is started. */
class QuestCountingTests {

    private static final Tally.Filter ANY = new Tally.Filter(null, null);
    private static final UUID BENCH = UUID.randomUUID();
    private static final UUID ROW = UUID.randomUUID();
    private static final UUID PLANK = UUID.randomUUID();

    // A Monday.
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 23);

    private static final List<Done> WEEK = List.of(
            new Done(MONDAY, List.of(new Done.Part(BENCH, Skill.PUSH, 4, 32, 0), new Done.Part(ROW, Skill.PULL, 3, 30, 0))),
            // Two sessions on one day.
            new Done(MONDAY, List.of(new Done.Part(PLANK, Skill.CORE, 2, 0, 90))),
            new Done(MONDAY.plusDays(2), List.of(new Done.Part(BENCH, Skill.PUSH, 5, 25, 0))),
            // A workout without sets is not training.
            new Done(MONDAY.plusDays(4), List.of()));

    @Test
    void everyMetricAddsUpTheSetsThatCount() {
        assertThat(Tally.of(Metric.WORKOUTS, ANY, WEEK, 1)).isEqualTo(3);
        assertThat(Tally.of(Metric.SETS, ANY, WEEK, 1)).isEqualTo(14);
        assertThat(Tally.of(Metric.REPS, ANY, WEEK, 1)).isEqualTo(87);
        assertThat(Tally.of(Metric.HOLD_SECONDS, ANY, WEEK, 1)).isEqualTo(90);
        assertThat(Tally.of(Metric.TRAINING_DAYS, ANY, WEEK, 1)).isEqualTo(2);
        assertThat(Tally.of(Metric.SKILLS_TRAINED, ANY, WEEK, 1)).isEqualTo(3);
        assertThat(Tally.of(Metric.STREAK_WEEKS, ANY, WEEK, 1)).isEqualTo(1);
        assertThat(Tally.of(Metric.SETS, ANY, List.of(), 1)).isZero();
    }

    @Test
    void aFilterLeavesOnlyTheSetsOfItsSkillOrExercise() {
        Tally.Filter push = new Tally.Filter(Skill.PUSH, null);
        Tally.Filter rows = new Tally.Filter(null, ROW);

        assertThat(Tally.of(Metric.SETS, push, WEEK, 1)).isEqualTo(9);
        assertThat(Tally.of(Metric.WORKOUTS, push, WEEK, 1)).isEqualTo(2);
        assertThat(Tally.of(Metric.TRAINING_DAYS, push, WEEK, 1)).isEqualTo(2);
        assertThat(Tally.of(Metric.REPS, rows, WEEK, 1)).isEqualTo(30);
        assertThat(Tally.of(Metric.TRAINING_DAYS, rows, WEEK, 1)).isEqualTo(1);
        assertThat(Tally.of(Metric.SETS, new Tally.Filter(Skill.LEGS, null), WEEK, 1)).isZero();
        // Both at once: sets of that exercise, if it trains that skill.
        assertThat(Tally.of(Metric.SETS, new Tally.Filter(Skill.PUSH, ROW), WEEK, 1)).isZero();
    }

    @Test
    void aPeriodIsADayOrAWeekFromMonday() {
        assertThat(Periods.weekOf(MONDAY)).isEqualTo(MONDAY);
        assertThat(Periods.weekOf(MONDAY.plusDays(6))).isEqualTo(MONDAY);
        assertThat(Periods.weekOf(MONDAY.minusDays(1))).isEqualTo(MONDAY.minusWeeks(1));
        assertThat(Periods.startOf(QuestKind.DAILY, MONDAY.plusDays(2))).isEqualTo(MONDAY.plusDays(2));
        assertThat(Periods.endOf(QuestKind.DAILY, MONDAY)).isEqualTo(MONDAY.plusDays(1));
        assertThat(Periods.endOf(QuestKind.WEEKLY, MONDAY)).isEqualTo(MONDAY.plusWeeks(1));
        assertThat(Periods.isStart(QuestKind.WEEKLY, MONDAY)).isTrue();
        assertThat(Periods.isStart(QuestKind.WEEKLY, MONDAY.plusDays(1))).isFalse();

        assertThat(Tally.within(WEEK, QuestKind.DAILY, MONDAY)).hasSize(2);
        assertThat(Tally.within(WEEK, QuestKind.DAILY, MONDAY.plusDays(1))).isEmpty();
        assertThat(Tally.within(WEEK, QuestKind.WEEKLY, MONDAY)).hasSize(4);
        assertThat(Tally.within(WEEK, QuestKind.WEEKLY, MONDAY.plusWeeks(1))).isEmpty();
    }

    @Test
    void aStreakCountsWeeksInARowAndTheRunningWeekDoesNotBreakIt() {
        // Trained in three weeks in a row, then missed one, then one more.
        List<LocalDate> days = List.of(
                MONDAY.minusWeeks(5).plusDays(1),
                MONDAY.minusWeeks(4),
                MONDAY.minusWeeks(4).plusDays(3),
                MONDAY.minusWeeks(3).plusDays(6),
                MONDAY.minusWeeks(1).plusDays(2));

        assertThat(Streaks.longest(days, 1)).isEqualTo(3);
        // Nothing yet this week: last week's streak still stands, on Monday as on Sunday.
        assertThat(Streaks.current(days, 1, MONDAY)).isEqualTo(1);
        assertThat(Streaks.current(days, 1, MONDAY.plusDays(6))).isEqualTo(1);
        // A week later it is gone.
        assertThat(Streaks.current(days, 1, MONDAY.plusWeeks(1))).isZero();
        // Back then it was three.
        assertThat(Streaks.current(days, 1, MONDAY.minusWeeks(3).plusDays(6))).isEqualTo(3);
        assertThat(Streaks.current(days, 1, MONDAY.minusWeeks(2).plusDays(6))).isEqualTo(3);
        assertThat(Streaks.current(List.of(), 1, MONDAY)).isZero();
        assertThat(Streaks.longest(List.of(), 1)).isZero();
    }

    @Test
    void aWeekCountsWithEnoughDifferentDays() {
        List<LocalDate> days = List.of(
                // Two days.
                MONDAY.minusWeeks(2),
                MONDAY.minusWeeks(2).plusDays(3),
                // The same day twice is one day.
                MONDAY.minusWeeks(1).plusDays(1),
                MONDAY.minusWeeks(1).plusDays(1),
                MONDAY,
                MONDAY.plusDays(4));

        assertThat(Streaks.longest(days, 1)).isEqualTo(3);
        assertThat(Streaks.longest(days, 2)).isEqualTo(1);
        assertThat(Streaks.current(days, 2, MONDAY.plusDays(5))).isEqualTo(1);
        assertThat(Streaks.longest(days, 3)).isZero();
    }

    @Test
    void rulesThatCannotBeMeantAreRefused() {
        assertThat(QuestRules.fromJson("{\"streak\": {\"daysPerWeek\": 2}, \"claim\": {\"days\": 3}}"))
                .isEqualTo(new QuestRules(new QuestRules.Streak(2), new QuestRules.Claim(3)));
        assertThatThrownBy(() -> new QuestRules.Streak(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QuestRules.Streak(8)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QuestRules.Claim(-1)).isInstanceOf(IllegalArgumentException.class);
        // A misspelt name must not count as left out.
        assertThatThrownBy(() -> QuestRules.fromJson("{\"streak\": {\"daysAWeek\": 2}, \"claim\": {\"days\": 3}}"))
                .isInstanceOf(RuntimeException.class);
    }
}

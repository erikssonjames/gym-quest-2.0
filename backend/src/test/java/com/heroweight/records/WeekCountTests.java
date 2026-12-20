package com.heroweight.records;

import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.integrity.Logging;
import com.heroweight.records.TrainingWeeks.Compared;
import com.heroweight.records.TrainingWeeks.Count;
import com.heroweight.records.TrainingWeeks.DaysTrained;
import com.heroweight.records.TrainingWeeks.MuscleSets;
import com.heroweight.records.TrainingWeeks.Span;
import com.heroweight.records.TrainingWeeks.Week;
import com.heroweight.records.analysis.WeekCount;
import com.heroweight.records.personal.Marks;
import com.heroweight.records.personal.RecordedWorkout;
import com.heroweight.records.rules.RecordRules;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Exercises.Trains;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import com.heroweight.training.FinishedWorkouts.Times;
import com.heroweight.training.LoggedSet;
import com.heroweight.training.Muscle;
import com.heroweight.training.Skill;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** A week of training next to the weeks before it, worked out by hand next to what the code makes of it. */
class WeekCountTests {

    private static final RecordRules RULES = new RecordRules(
            new RecordRules.Estimate(12),
            new RecordRules.Board(50),
            new RecordRules.Analysis(90, 60, 4, 14, 1, 4, 21, 3660),
            new RecordRules.Week(4, 8, 3));

    private static final ZoneId STOCKHOLM = ZoneId.of("Europe/Stockholm");
    private static final LocalDate MONDAY = LocalDate.of(2026, 11, 2);
    private static final UUID BENCH = UUID.randomUUID();
    private static final UUID SQUAT = UUID.randomUUID();
    private static final Map<UUID, Trains> TRAINS = Map.of(
            BENCH,
            new Trains("Bench Press", ExerciseKind.WEIGHTS, List.of(Muscle.CHEST), List.of(Muscle.TRICEPS)),
            SQUAT,
            new Trains("Back Squat", ExerciseKind.WEIGHTS, List.of(Muscle.QUADS, Muscle.GLUTES), List.of()));

    /** Sessions as records, training and the clock know them. */
    private final List<RecordedWorkout> counting = new ArrayList<>();

    private final Map<UUID, List<DoneSet>> sets = new HashMap<>();
    private final Map<UUID, Times> times = new HashMap<>();

    @Test
    void aWeekIsToldNextToTheOneBeforeAndTheAverageOfFour() {
        eightWeeks();

        Week week = count(local()).orElseThrow();
        assertThat(week.firstWeek()).isEqualTo(MONDAY.minusWeeks(7));
        assertThat(week.averagesFrom()).isEqualTo(MONDAY.minusWeeks(3));
        assertThat(week.sessions()).hasSize(3);
        // Last week: two sessions of one set. Before it, 1, 2 and 2 sessions: 7 over 4 weeks.
        assertCount(week, Count.SESSIONS, "3", "2", "1.8");
        assertCount(week, Count.TRAINING_DAYS, "3", "2", "1.8");
        assertCount(week, Count.SETS, "3", "2", "1.8");
        // 100 + 102 + 95 kg, each for one rep. Last week 97 + 95. Before: 192, 98, 191, 188.
        assertCount(week, Count.VOLUME, "297", "192", "167.3");
        assertCount(week, Count.MINUTES, "180", "120", "105.0");
    }

    @Test
    void anExerciseHasImprovedWhenItsBestOfFourWeeksIsAboveTheFourBefore() {
        eightWeeks();

        TrainingWeeks.Improved bench = count(local()).orElseThrow().improvements().getFirst();
        assertThat(bench.exerciseName()).isEqualTo("Bench Press");
        assertThat(bench.measure()).isEqualTo(Measure.ONE_REP_MAX);
        // From 95 kg, six weeks ago, to 102 kg, this Thursday: 7 / 95 = 7.4%.
        assertThat(bench.before().value()).isEqualByComparingTo("95");
        assertThat(bench.before().day()).isEqualTo(MONDAY.minusWeeks(6).plusDays(1));
        assertThat(bench.now().value()).isEqualByComparingTo("102");
        assertThat(bench.now().day()).isEqualTo(MONDAY.plusDays(3));
        assertThat(bench.percent()).isEqualByComparingTo("7.4");
        assertThat(bench.sessions()).isEqualTo(9);
        // The squat went down, and so is not among them.
        assertThat(count(local()).orElseThrow().improvements()).hasSize(1);
    }

    @Test
    void anExerciseWithoutANewBestForFourSessionsOverThreeWeeksIsOnAPlateau() {
        eightWeeks();

        assertThat(count(local()).orElseThrow().plateaus()).singleElement().satisfies(plateau -> {
            assertThat(plateau.exerciseName()).isEqualTo("Back Squat");
            assertThat(plateau.best().value()).isEqualByComparingTo("100");
            assertThat(plateau.best().day()).isEqualTo(MONDAY.minusWeeks(5).plusDays(4));
            assertThat(plateau.sessions()).isEqualTo(4);
        });
    }

    @Test
    void aRecordBeatenTwiceInAWeekIsToldOnceFromWhereItStood() {
        eightWeeks();

        List<TrainingWeeks.Broken> records = count(local()).orElseThrow().records();
        assertThat(records)
                .extracting(TrainingWeeks.Broken::text)
                .containsExactly(
                        "Bench Press: 102 kg for 1 rep, up from 98 kg",
                        "Bench Press: an estimated 102 kg for one rep, up from 98 kg");
        UUID thursday = counting.stream()
                .filter(workout -> workout.getOccurredAt().equals(at(MONDAY.plusDays(3))))
                .findFirst()
                .orElseThrow()
                .getId();
        assertThat(records).extracting(TrainingWeeks.Broken::workoutId).containsOnly(thursday);
    }

    @Test
    void directAndIndirectSetsAreToldApartAndNextToTheirAverage() {
        eightWeeks();

        Week week = count(local()).orElseThrow();
        assertThat(week.muscles())
                .containsExactly(
                        new MuscleSets(Muscle.CHEST, 2, 0, new BigDecimal("1.0")),
                        new MuscleSets(Muscle.TRICEPS, 0, 2, new BigDecimal("0.0")),
                        new MuscleSets(Muscle.GLUTES, 1, 0, new BigDecimal("0.8")),
                        new MuscleSets(Muscle.QUADS, 1, 0, new BigDecimal("0.8")));
        assertThat(week.weeks())
                .extracting(DaysTrained::days)
                .containsExactly(1, 1, 2, 2, 2, 1, 2, 3);
        assertThat(week.weeks().getFirst().monday()).isEqualTo(MONDAY.minusWeeks(7));
    }

    @Test
    void theFirstWeekHasNothingToBeComparedWith() {
        session(MONDAY.plusDays(2), BENCH, 60);

        Week week = count(local()).orElseThrow();
        assertThat(week.firstWeek()).isEqualTo(MONDAY);
        assertThat(week.averagesFrom()).isEqualTo(MONDAY.plusWeeks(4));
        assertThat(week.counts()).allSatisfy(count -> {
            assertThat(count.lastWeek()).isNull();
            assertThat(count.average()).isNull();
        });
        assertThat(week.muscles()).allSatisfy(muscle -> assertThat(muscle.averageDirectSets())
                .isNull());
        assertThat(week.weeks()).containsExactly(new DaysTrained(MONDAY, 1));
        assertThat(week.records()).isEmpty();
    }

    @Test
    void aWeekWithoutTrainingIsOneOfNothing() {
        session(MONDAY.minusWeeks(2).plusDays(1), BENCH, 60);
        session(MONDAY.plusDays(1), BENCH, 62);

        Week week = count(local()).orElseThrow();
        assertCount(week, Count.SESSIONS, "1", "0", null);
        assertThat(week.weeks()).extracting(DaysTrained::days).containsExactly(1, 0, 1);
    }

    @Test
    void aWeekWithoutASessionHasNoReport() {
        session(MONDAY.minusWeeks(1).plusDays(1), BENCH, 60);

        assertThat(count(local())).isEmpty();
    }

    @Test
    void aSessionIsInTheWeekBetweenTheTwoMomentsWhateverTheCalendarSays() {
        // The week before was closed in New York, so this one begins five hours into Monday here.
        Instant from = MONDAY.atTime(6, 0).atZone(STOCKHOLM).toInstant();
        Span span = new Span(MONDAY, STOCKHOLM, from, local().to());
        Instant early = MONDAY.atTime(4, 0).atZone(STOCKHOLM).toInstant();
        Instant late = MONDAY.plusDays(6).atTime(23, 30).atZone(STOCKHOLM).toInstant();
        session(early, BENCH, 60);
        session(late, BENCH, 62);

        Week week = count(span).orElseThrow();
        // Monday at four belongs to the week before, and its last day.
        assertThat(week.sessions()).extracting(TrainingWeeks.Session::at).containsExactly(late);
        assertThat(week.sessions().getFirst().day()).isEqualTo(MONDAY.plusDays(6));
        assertCount(week, Count.SESSIONS, "1", "1", null);
        assertThat(week.weeks()).containsExactly(new DaysTrained(MONDAY.minusWeeks(1), 1), new DaysTrained(MONDAY, 1));
    }

    @Test
    void aSessionThatIsGoneFromTrainingIsLeftOut() {
        session(MONDAY.plusDays(1), BENCH, 60);
        UUID gone = session(MONDAY.plusDays(2), BENCH, 62);
        sets.remove(gone);
        times.remove(gone);

        assertThat(count(local()).orElseThrow().sessions()).hasSize(1);
    }

    /**
     * Eight weeks of bench presses and squats, one rep each so that the estimate is the weight. The bench
     * press rises from 95 to 102 kg; the squat was 100 kg five weeks ago and 95 since.
     */
    private void eightWeeks() {
        session(week(7, 1), BENCH, 90);
        session(week(6, 1), BENCH, 95);
        session(week(5, 1), BENCH, 92);
        session(week(5, 4), SQUAT, 100);
        session(week(4, 1), BENCH, 93);
        session(week(4, 4), SQUAT, 95);
        session(week(3, 1), BENCH, 96);
        session(week(3, 4), SQUAT, 95);
        session(week(2, 1), BENCH, 98);
        session(week(1, 1), BENCH, 97);
        session(week(1, 4), SQUAT, 95);
        session(week(0, 1), BENCH, 100);
        session(week(0, 3), BENCH, 102);
        session(week(0, 4), SQUAT, 95);
    }

    private static LocalDate week(int back, int day) {
        return MONDAY.minusWeeks(back).plusDays(day);
    }

    private Optional<Week> count(Span span) {
        WeekCount count = new WeekCount(span, RULES);
        List<RecordedWorkout> before = counting.stream()
                .filter(workout -> workout.getOccurredAt().isBefore(span.to()))
                .toList();
        // Only what the count asks for in full is handed over, as the service does.
        List<UUID> asked = count.countedInFull(before);
        Map<UUID, List<DoneSet>> askedSets = new HashMap<>();
        Map<UUID, Times> askedTimes = new HashMap<>();
        asked.stream().filter(sets::containsKey).forEach(id -> {
            askedSets.put(id, sets.get(id));
            askedTimes.put(id, times.get(id));
        });
        return count.of(before, askedSets, askedTimes, TRAINS);
    }

    private static Span local() {
        return new Span(
                MONDAY,
                STOCKHOLM,
                MONDAY.atStartOfDay(STOCKHOLM).toInstant(),
                MONDAY.plusWeeks(1).atStartOfDay(STOCKHOLM).toInstant());
    }

    private static Instant at(LocalDate day) {
        return day.atTime(LocalTime.of(18, 0)).atZone(STOCKHOLM).toInstant();
    }

    private UUID session(LocalDate day, UUID exercise, int weightKg) {
        return session(at(day), exercise, weightKg);
    }

    /** A session of one set of one rep that ended then and took an hour. */
    private UUID session(Instant at, UUID exercise, int weightKg) {
        UUID id = UUID.randomUUID();
        Trains trains = TRAINS.get(exercise);
        BigDecimal weight = BigDecimal.valueOf(weightKg);
        LoggedSet set = new LoggedSet(exercise, trains.name(), trains.kind(), Skill.PUSH, 1, weight, null, at);
        RecordedWorkout workout = RecordedWorkout.finished(id, null, at, Marks.of(List.of(set), RULES), at);
        workout.heardAssessment(false, Logging.LIVE, at, at);
        counting.add(workout);
        sets.put(id, List.of(new DoneSet(id, exercise, 1, weight, null)));
        times.put(id, new Times(at.minus(Duration.ofHours(1)), at));
        return id;
    }

    private static void assertCount(Week week, Count count, String value, String lastWeek, String average) {
        Compared found = week.counts().stream()
                .filter(one -> one.count() == count)
                .findFirst()
                .orElseThrow();
        assertThat(found.value()).as(count.name()).isEqualByComparingTo(value);
        if (lastWeek == null) {
            assertThat(found.lastWeek()).as(count + " last week").isNull();
        } else {
            assertThat(found.lastWeek()).as(count + " last week").isEqualByComparingTo(lastWeek);
        }
        if (average == null) {
            assertThat(found.average()).as(count + " average").isNull();
        } else {
            assertThat(found.average()).as(count + " average").isEqualByComparingTo(average);
        }
    }
}

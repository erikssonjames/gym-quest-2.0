package com.heroweight.quests.play;

import com.heroweight.quests.catalog.Metric;
import com.heroweight.quests.catalog.Periods;
import com.heroweight.quests.catalog.QuestKind;
import com.heroweight.training.Skill;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * Counting: how much of a metric a set of workouts adds up to. This is all a quest's objective is:
 * a metric, which sets count, and the stretch of time the workouts are taken from. Nothing is
 * stored; progress is counted anew from the workouts that count.
 */
public final class Tally {

    private Tally() {}

    /**
     * Which sets count.
     *
     * @param skill only sets of this skill, or null
     * @param exerciseId only sets of this exercise, or null
     */
    public record Filter(Skill skill, UUID exerciseId) {

        boolean takes(Done.Part part) {
            return (skill == null || skill == part.skill()) && (exerciseId == null || exerciseId.equals(part.exerciseId()));
        }
    }

    /**
     * @param workouts the workouts of the stretch of time that is being counted
     * @param daysPerWeek how many training days a week needs to count towards a streak
     */
    public static long of(Metric metric, Filter filter, Collection<Done> workouts, int daysPerWeek) {
        return switch (metric) {
            case WORKOUTS -> workouts.stream().filter(workout -> counts(workout, filter)).count();
            case SETS -> sum(workouts, filter, Done.Part::sets);
            case REPS -> sum(workouts, filter, Done.Part::reps);
            case HOLD_SECONDS -> sum(workouts, filter, Done.Part::seconds);
            case TRAINING_DAYS -> days(workouts, filter).stream().distinct().count();
            case SKILLS_TRAINED ->
                workouts.stream()
                        .flatMap(workout -> workout.parts().stream())
                        .filter(filter::takes)
                        .map(Done.Part::skill)
                        .distinct()
                        .count();
            case STREAK_WEEKS -> Streaks.longest(days(workouts, filter), daysPerWeek);
        };
    }

    /** The workouts of one period: a day or a week. */
    public static List<Done> within(Collection<Done> workouts, QuestKind kind, LocalDate period) {
        LocalDate end = Periods.endOf(kind, period);
        return workouts.stream()
                .filter(workout -> !workout.day().isBefore(period) && workout.day().isBefore(end))
                .toList();
    }

    /** The days with at least one set that counts. A day is listed once per workout. */
    public static List<LocalDate> days(Collection<Done> workouts, Filter filter) {
        return workouts.stream().filter(workout -> counts(workout, filter)).map(Done::day).toList();
    }

    private static boolean counts(Done workout, Filter filter) {
        return workout.parts().stream().anyMatch(filter::takes);
    }

    private static long sum(Collection<Done> workouts, Filter filter, ToIntFunction<Done.Part> amount) {
        return workouts.stream()
                .flatMap(workout -> workout.parts().stream())
                .filter(filter::takes)
                .mapToInt(amount)
                .sum();
    }
}

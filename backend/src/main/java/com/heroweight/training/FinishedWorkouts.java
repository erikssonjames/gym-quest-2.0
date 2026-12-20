package com.heroweight.training;

import com.heroweight.training.catalog.Catalog;
import com.heroweight.training.workout.Workout;
import com.heroweight.training.workout.WorkoutRepository;
import com.heroweight.training.workout.WorkoutSet;
import com.heroweight.training.workout.WorkoutSetRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What another module may ask training about a workout that is over: what it was, in outline. A
 * finished workout no longer changes, so what is read here stays true until the workout is
 * deleted, and {@link WorkoutDeleted} tells of that.
 */
@Service
public class FinishedWorkouts {

    /** One exercise of a workout, and how many sets of it were done. */
    public record Exercise(UUID exerciseId, String name, int sets) {}

    /**
     * A finished workout in outline.
     *
     * @param name the name its player gave it or its plan has, or null
     * @param exercises in the order they were first done
     */
    public record Outline(
            UUID workoutId,
            UUID userId,
            String name,
            Instant startedAt,
            Instant finishedAt,
            int sets,
            BigDecimal volumeKg,
            List<Exercise> exercises) {}

    /**
     * One set that was done. Which of reps, weight and seconds it has depends on the exercise's kind.
     *
     * @param weightKg the weight lifted, or for bodyweight exercises and holds the weight added, if any
     */
    public record DoneSet(UUID workoutId, UUID exerciseId, Integer reps, BigDecimal weightKg, Integer seconds) {}

    /** When a workout began and ended, by the phone's word. */
    public record Times(Instant startedAt, Instant finishedAt) {}

    private final WorkoutRepository workouts;
    private final WorkoutSetRepository sets;
    private final Catalog catalog;

    FinishedWorkouts(WorkoutRepository workouts, WorkoutSetRepository sets, Catalog catalog) {
        this.workouts = workouts;
        this.sets = sets;
        this.catalog = catalog;
    }

    /** A finished workout of this player. Empty for one that is not theirs, not finished, or gone. */
    @Transactional(readOnly = true)
    public Optional<Outline> find(UUID userId, UUID workoutId) {
        return workouts.findById(workoutId)
                .filter(workout -> workout.getUserId().equals(userId))
                .filter(Workout::isFinished)
                .map(this::outline);
    }

    /** The sets of this exercise in each finished workout of the player, in order, by the workout's id. */
    @Transactional(readOnly = true)
    public Map<UUID, List<DoneSet>> setsOf(UUID userId, UUID exerciseId) {
        return byWorkout(sets.findOfExercise(userId, exerciseId));
    }

    /**
     * Every set of these workouts, in order, by the workout's id. One that is not the player's, not
     * finished, or gone is left out.
     */
    @Transactional(readOnly = true)
    public Map<UUID, List<DoneSet>> setsIn(UUID userId, Collection<UUID> workoutIds) {
        return workoutIds.isEmpty() ? Map.of() : byWorkout(sets.findInWorkouts(userId, workoutIds));
    }

    /** When these workouts began and ended, by id. One that is not the player's, or gone, is left out. */
    @Transactional(readOnly = true)
    public Map<UUID, Times> timesOf(UUID userId, Collection<UUID> workoutIds) {
        return workouts.findAllById(workoutIds).stream()
                .filter(workout -> workout.getUserId().equals(userId))
                .filter(Workout::isFinished)
                .collect(Collectors.toMap(
                        Workout::getId, workout -> new Times(workout.getStartedAt(), workout.getFinishedAt())));
    }

    private static Map<UUID, List<DoneSet>> byWorkout(List<WorkoutSet> found) {
        return found.stream()
                .map(set -> new DoneSet(
                        set.getWorkoutId(),
                        set.getExerciseId(),
                        set.getReps(),
                        set.getWeightKg(),
                        set.getDurationSeconds()))
                .collect(Collectors.groupingBy(DoneSet::workoutId));
    }

    private Outline outline(Workout workout) {
        Map<UUID, Integer> setsOf = new LinkedHashMap<>();
        for (WorkoutSet set : sets.findByWorkoutIdOrderByPosition(workout.getId())) {
            setsOf.merge(set.getExerciseId(), 1, Integer::sum);
        }
        Map<UUID, Catalog.Entry> entries = catalog.require(setsOf.keySet());
        List<Exercise> exercises = new ArrayList<>();
        setsOf.forEach(
                (exerciseId, count) -> exercises.add(new Exercise(exerciseId, entries.get(exerciseId).name(), count)));
        return new Outline(
                workout.getId(),
                workout.getUserId(),
                workout.getName(),
                workout.getStartedAt(),
                workout.getFinishedAt(),
                workout.getSetCount(),
                workout.getVolumeKg(),
                List.copyOf(exercises));
    }
}

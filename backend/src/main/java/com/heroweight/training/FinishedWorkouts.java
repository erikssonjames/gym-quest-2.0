package com.heroweight.training;

import com.heroweight.training.catalog.Catalog;
import com.heroweight.training.workout.Workout;
import com.heroweight.training.workout.WorkoutRepository;
import com.heroweight.training.workout.WorkoutSet;
import com.heroweight.training.workout.WorkoutSetRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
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
     * What one workout had of one exercise.
     *
     * @param volumeKg the weight of every set times its reps; zero for sets without weight
     */
    public record Work(int sets, BigDecimal volumeKg) {}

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

    /** How much of this exercise each finished workout of the player had, by the workout's id. */
    @Transactional(readOnly = true)
    public Map<UUID, Work> workOn(UUID userId, UUID exerciseId) {
        return sets.sumUpByWorkout(userId, exerciseId).stream()
                .collect(Collectors.toMap(
                        WorkoutSetRepository.Sum::getWorkoutId, sum -> new Work(sum.getSets(), sum.getVolumeKg())));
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

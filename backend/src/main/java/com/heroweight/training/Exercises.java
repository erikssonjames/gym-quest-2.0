package com.heroweight.training;

import com.heroweight.training.catalog.Catalog;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** The exercises a workout can be put together from, and what they train, for other modules. */
@Service
public class Exercises {

    /** @param slug a stable name for the exercise, such as {@code bench-press} */
    public record Choice(
            UUID id,
            String slug,
            String name,
            ExerciseKind kind,
            MuscleGroup muscleGroup,
            Equipment equipment) {}

    /**
     * What an exercise trains.
     *
     * @param primary what it is done for: a set of it is a direct set for each of these
     * @param secondary what works along: a set of it is an indirect set for each of these
     */
    public record Trains(String name, ExerciseKind kind, List<Muscle> primary, List<Muscle> secondary) {}

    private final Catalog catalog;

    Exercises(Catalog catalog) {
        this.catalog = catalog;
    }

    /** Every exercise that can still be picked, by name. A retired one is left out. */
    public List<Choice> available() {
        return catalog.all().stream()
                .filter(exercise -> !exercise.retired())
                .map(exercise -> new Choice(
                        exercise.id(),
                        exercise.slug(),
                        exercise.name(),
                        exercise.kind(),
                        exercise.muscleGroup(),
                        exercise.equipment()))
                .toList();
    }

    /** What these exercises train, by id, the retired ones too. They must be in the catalog. */
    public Map<UUID, Trains> trainedBy(Collection<UUID> exerciseIds) {
        return catalog.require(exerciseIds).values().stream()
                .collect(Collectors.toMap(
                        Catalog.Entry::id,
                        exercise -> new Trains(
                                exercise.name(),
                                exercise.kind(),
                                exercise.primaryMuscles(),
                                exercise.secondaryMuscles())));
    }
}

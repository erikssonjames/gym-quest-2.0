package com.heroweight.training;

import com.heroweight.training.catalog.Catalog;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** The exercises a workout can be put together from, for other modules. */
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
}

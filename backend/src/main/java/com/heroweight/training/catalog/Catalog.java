package com.heroweight.training.catalog;

import com.heroweight.platform.ApiException;
import com.heroweight.training.Equipment;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Muscle;
import com.heroweight.training.MuscleGroup;
import com.heroweight.training.Skill;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The exercise catalog, for the app to show and for plans and workouts to check their exercises against. */
@Service
public class Catalog {

    /**
     * One exercise as the app sees it.
     *
     * @param maxWeightKg the most one set can weigh; for bodyweight exercises and holds, the most that can be added
     * @param maxReps the most reps one set can have, or null for a hold
     * @param maxSeconds the longest one hold can last, or null for anything else
     * @param primaryMuscles what the exercise is done for, at least one
     * @param secondaryMuscles what works along
     */
    public record Entry(
            UUID id,
            String slug,
            String name,
            ExerciseKind kind,
            MuscleGroup muscleGroup,
            Skill skill,
            Equipment equipment,
            BigDecimal maxWeightKg,
            Integer maxReps,
            Integer maxSeconds,
            List<Muscle> primaryMuscles,
            List<Muscle> secondaryMuscles,
            boolean retired) {}

    private final ExerciseRepository exercises;

    Catalog(ExerciseRepository exercises) {
        this.exercises = exercises;
    }

    /** Every exercise, retired ones included, by name. */
    @Transactional(readOnly = true)
    public List<Entry> all() {
        return exercises.findAll().stream()
                .map(Catalog::toEntry)
                .sorted(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * The exercises with these ids, by id. Throws {@code unknown_exercise} when one of them is not in
     * the catalog. A retired exercise is found: a plan made before it was retired still works.
     */
    @Transactional(readOnly = true)
    public Map<UUID, Entry> require(Collection<UUID> ids) {
        Set<UUID> wanted = Set.copyOf(ids);
        Map<UUID, Entry> found = exercises.findAllById(wanted).stream()
                .map(Catalog::toEntry)
                .collect(Collectors.toMap(Entry::id, Function.identity()));
        if (found.size() != wanted.size()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "unknown_exercise", "One of the exercises is not in the catalog.");
        }
        return found;
    }

    private static Entry toEntry(Exercise exercise) {
        return new Entry(
                exercise.getId(),
                exercise.getSlug(),
                exercise.getName(),
                exercise.getKind(),
                exercise.getMuscleGroup(),
                exercise.getSkill(),
                exercise.getEquipment(),
                exercise.getMaxWeightKg(),
                exercise.getMaxReps(),
                exercise.getMaxSeconds(),
                exercise.getPrimaryMuscles(),
                exercise.getSecondaryMuscles(),
                exercise.isRetired());
    }
}

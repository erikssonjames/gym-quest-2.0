package com.heroweight.records.analysis;

import com.heroweight.training.Exercises.Trains;
import com.heroweight.training.FinishedWorkouts.DoneSet;
import com.heroweight.training.Muscle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * How much the sets of some sessions trained one muscle. A set is one direct set for every muscle its
 * exercise is done for, and one indirect set for every muscle that works along. The two are counted
 * apart and never added up: how much of a bench press the triceps do is nothing a number here knows.
 *
 * @param sessions how many sessions had a direct set of it
 * @param exercises what the sets were of, the direct ones first and then the one with the most sets
 */
public record MuscleWork(Muscle muscle, int directSets, int indirectSets, int sessions, List<Contribution> exercises) {

    /** @param direct whether the exercise is done for the muscle, or the muscle works along */
    public record Contribution(UUID exerciseId, String exerciseName, boolean direct, int sets) {}

    /**
     * @param sessions the sets of each session
     * @param exercises what every exercise among them trains
     */
    public static MuscleWork of(Muscle muscle, Collection<List<DoneSet>> sessions, Map<UUID, Trains> exercises) {
        Map<UUID, Integer> sets = new HashMap<>();
        int trained = 0;
        for (List<DoneSet> session : sessions) {
            session.forEach(set -> sets.merge(set.exerciseId(), 1, Integer::sum));
            if (session.stream().anyMatch(set -> exercises.get(set.exerciseId()).primary().contains(muscle))) {
                trained++;
            }
        }
        List<Contribution> contributions = new ArrayList<>();
        sets.forEach((exerciseId, count) -> {
            Trains exercise = exercises.get(exerciseId);
            boolean direct = exercise.primary().contains(muscle);
            if (direct || exercise.secondary().contains(muscle)) {
                contributions.add(new Contribution(exerciseId, exercise.name(), direct, count));
            }
        });
        contributions.sort(Comparator.comparing(Contribution::direct)
                .thenComparing(Contribution::sets)
                .reversed()
                .thenComparing(Contribution::exerciseName));
        return new MuscleWork(
                muscle, total(contributions, true), total(contributions, false), trained, List.copyOf(contributions));
    }

    private static int total(List<Contribution> contributions, boolean direct) {
        return contributions.stream()
                .filter(contribution -> contribution.direct() == direct)
                .mapToInt(Contribution::sets)
                .sum();
    }
}

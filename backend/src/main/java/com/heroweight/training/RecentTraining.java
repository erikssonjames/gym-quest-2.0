package com.heroweight.training;

import com.heroweight.training.workout.WorkoutSetRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a player has trained lately, for other modules: which exercises and how many sets of each.
 * On purpose it says nothing about weights or reps, so that whoever asks cannot pass them on.
 */
@Service
public class RecentTraining {

    public record Done(UUID exerciseId, int sets) {}

    private final WorkoutSetRepository sets;

    RecentTraining(WorkoutSetRepository sets) {
        this.sets = sets;
    }

    /** The exercises of the workouts finished since then, the one with the most sets first. */
    @Transactional(readOnly = true)
    public List<Done> since(UUID userId, Instant since) {
        return sets.countByExerciseSince(userId, since).stream()
                .map(count -> new Done(count.getExerciseId(), count.getSets()))
                .toList();
    }
}

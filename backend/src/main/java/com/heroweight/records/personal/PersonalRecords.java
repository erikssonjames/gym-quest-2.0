package com.heroweight.records.personal;

import com.heroweight.records.Measure;
import com.heroweight.training.ExerciseKind;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A player's personal records. Nothing here is stored: a record is the highest mark among the
 * workouts that count, worked out every time it is asked for. A workout that is deleted, or whose
 * XP a reviewer takes back, takes its records with it, and the record before it is the record
 * again.
 */
@Service
public class PersonalRecords {

    /**
     * A record as it stands: the best set of an exercise by one measure.
     *
     * @param achievedAt when the workout it is from counted as done
     */
    public record Best(Mark mark, UUID workoutId, Instant achievedAt) {}

    /**
     * The records of one exercise.
     *
     * @param bests one per measure the player has a set for, in the order of {@link Measure}
     */
    public record OfExercise(UUID exerciseId, String exerciseName, ExerciseKind kind, List<Best> bests) {

        /** When the latest of them was set. */
        public Instant latest() {
            return bests.stream().map(Best::achievedAt).max(Comparator.naturalOrder()).orElseThrow();
        }
    }

    /**
     * A record a workout set when it was done.
     *
     * @param previous the record it beat
     */
    public record Broken(Mark mark, BigDecimal previous) {}

    private record Key(UUID exerciseId, Measure measure) {}

    private final RecordBook book;

    PersonalRecords(RecordBook book) {
        this.book = book;
    }

    /** Every exercise the player has a record in, the one with the latest record first. */
    @Transactional(readOnly = true)
    public List<OfExercise> of(UUID userId) {
        Map<UUID, List<Best>> byExercise = new LinkedHashMap<>();
        bests(book.counting(userId)).values().forEach(best -> byExercise
                .computeIfAbsent(best.mark().exerciseId(), id -> new ArrayList<>())
                .add(best));
        return byExercise.values().stream()
                .map(bests -> {
                    bests.sort(Comparator.comparing(best -> best.mark().measure()));
                    // The name the exercise had the last time the player did it.
                    Mark latest = bests.stream()
                            .max(Comparator.comparing(Best::achievedAt))
                            .orElseThrow()
                            .mark();
                    return new OfExercise(latest.exerciseId(), latest.exerciseName(), latest.kind(), List.copyOf(bests));
                })
                .sorted(Comparator.comparing(OfExercise::latest).reversed().thenComparing(OfExercise::exerciseName))
                .toList();
    }

    /**
     * The records a workout set: its marks that were higher than anything the player had done
     * before it. The first time an exercise is done sets no record, because there is nothing to
     * beat. Empty for a workout that does not count, or is not known (yet).
     */
    @Transactional(readOnly = true)
    public List<Broken> brokenBy(UUID userId, UUID workoutId) {
        return broken(book.counting(userId), Set.of(workoutId)).stream()
                .map(BrokenIn::record)
                .toList();
    }

    /**
     * A record that was broken, and the workout that did it.
     *
     * @param record the record as it stood when these workouts were over, and what it was before them
     */
    public record BrokenIn(UUID workoutId, Broken record) {}

    /**
     * The records that some workouts, which follow each other, set together. One that was broken twice
     * among them is told once, as the last of them left it.
     *
     * @param counting the workouts that count, the earliest first
     * @param among the ones that are asked about
     */
    public static List<BrokenIn> broken(List<RecordedWorkout> counting, Set<UUID> among) {
        Map<Key, Mark> standing = new HashMap<>();
        Map<Key, BrokenIn> broken = new LinkedHashMap<>();
        for (RecordedWorkout workout : counting) {
            for (Mark mark : workout.marks()) {
                Key key = new Key(mark.exerciseId(), mark.measure());
                Mark held = standing.get(key);
                if (held != null && !mark.beats(held)) {
                    continue;
                }
                standing.put(key, mark);
                if (held != null && among.contains(workout.getId())) {
                    BrokenIn earlier = broken.get(key);
                    BigDecimal previous = earlier == null ? held.value() : earlier.record().previous();
                    broken.put(key, new BrokenIn(workout.getId(), new Broken(mark, previous)));
                }
            }
        }
        return List.copyOf(broken.values());
    }

    /** The highest mark per exercise and measure. Of two that are level the earlier one stands. */
    private static Map<Key, Best> bests(List<RecordedWorkout> earliestFirst) {
        Map<Key, Best> bests = new LinkedHashMap<>();
        for (RecordedWorkout workout : earliestFirst) {
            for (Mark mark : workout.marks()) {
                Key key = new Key(mark.exerciseId(), mark.measure());
                Best held = bests.get(key);
                if (held == null || mark.beats(held.mark())) {
                    bests.put(key, new Best(mark, workout.getId(), workout.getOccurredAt()));
                }
            }
        }
        return bests;
    }
}

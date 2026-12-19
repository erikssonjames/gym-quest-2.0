package com.heroweight.records.personal;

import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.platform.IdLocks;
import com.heroweight.records.rules.RecordRulesInForce;
import com.heroweight.training.WorkoutFinished;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The workouts records are worked out from. Each method writes down what another module reported
 * about a workout and answers whether that changed what counts. All of them can be asked twice and
 * do nothing the second time.
 *
 * <p>A workout is told of twice: by training, with its sets, and by integrity, with whether it
 * counts. Either can be first. A deletion can come before both. A reviewer's decision that comes
 * before the assessment it is about fails, and is handed in again.
 */
@Service
public class RecordBook {

    private static final Logger log = LoggerFactory.getLogger(RecordBook.class);

    private final RecordedWorkoutRepository workouts;
    private final RecordRulesInForce rules;
    private final IdLocks locks;
    private final Clock clock;

    RecordBook(RecordedWorkoutRepository workouts, RecordRulesInForce rules, IdLocks locks, Clock clock) {
        this.workouts = workouts;
        this.rules = rules;
        this.locks = locks;
        this.clock = clock;
    }

    /** Training finished a workout: its sets become marks. Returns whether it counts from now on. */
    @Transactional
    public boolean finished(WorkoutFinished workout) {
        // The assessment of the same workout is handled on another thread and may be at it right now.
        locks.lock(workout.workoutId());
        List<Mark> marks = Marks.of(workout.sets(), rules.get());
        Instant now = clock.instant();
        Optional<RecordedWorkout> known = workouts.findById(workout.workoutId());
        if (known.isPresent()) {
            return known.get().heardSets(marks, now);
        }
        // Integrity says when it counts as done. Until it has: when the phone says it ended, but
        // never later than the backend heard of it.
        Instant occurredAt =
                workout.finishedAt().isBefore(workout.receivedAt()) ? workout.finishedAt() : workout.receivedAt();
        workouts.save(RecordedWorkout.finished(workout.workoutId(), workout.userId(), occurredAt, marks, now));
        return false;
    }

    /** Integrity assessed a workout. Returns whether it counts from now on. */
    @Transactional
    public boolean assessed(WorkoutAssessed workout) {
        locks.lock(workout.workoutId());
        Instant now = clock.instant();
        Optional<RecordedWorkout> known = workouts.findById(workout.workoutId());
        boolean counts;
        if (known.isPresent()) {
            counts = known.get().heardAssessment(workout.held(), workout.logging(), workout.occurredAt(), now);
        } else {
            workouts.save(RecordedWorkout.assessed(
                    workout.workoutId(), workout.userId(), workout.held(), workout.logging(), workout.occurredAt(), now));
            counts = false;
        }
        log.atInfo()
                .addKeyValue("workoutId", workout.workoutId())
                .addKeyValue("counts", counts)
                .log("workout assessment taken in for records");
        return counts;
    }

    /** A reviewer decided about held XP. Returns whether the workout counts from now on. */
    @Transactional
    public boolean review(UUID userId, UUID workoutId, boolean approved) {
        locks.lock(workoutId);
        return assessed(userId, workoutId).review(approved, clock.instant());
    }

    /** A reviewer took the workout's XP back. Returns whether it counted until now. */
    @Transactional
    public boolean revoke(UUID userId, UUID workoutId) {
        locks.lock(workoutId);
        return assessed(userId, workoutId).revoke(clock.instant());
    }

    /** The sanction was lifted. Returns whether the workout counts again from now on. */
    @Transactional
    public boolean reinstate(UUID userId, UUID workoutId) {
        locks.lock(workoutId);
        return assessed(userId, workoutId).reinstate(clock.instant());
    }

    /** The player deleted the workout. Returns whether it counted until now. */
    @Transactional
    public boolean delete(UUID userId, UUID workoutId) {
        locks.lock(workoutId);
        Optional<RecordedWorkout> known = workouts.findById(workoutId);
        if (known.isEmpty()) {
            // Deleted before anything was heard of it. The row keeps what is on its way from counting.
            workouts.save(RecordedWorkout.deletedUnseen(workoutId, userId, clock.instant()));
            return false;
        }
        return known.get().delete(clock.instant());
    }

    /** The workouts of a player that count right now, the earliest first. */
    @Transactional(readOnly = true)
    public List<RecordedWorkout> counting(UUID userId) {
        return workouts.findByUserIdAndOccurredAtIsNotNullOrderByOccurredAtAscIdAsc(userId).stream()
                .filter(RecordedWorkout::counts)
                .toList();
    }

    /** One workout of a player, if it counts right now. */
    @Transactional(readOnly = true)
    public Optional<RecordedWorkout> counting(UUID userId, UUID workoutId) {
        return workouts.findById(workoutId)
                .filter(workout -> workout.getUserId().equals(userId))
                .filter(RecordedWorkout::counts);
    }

    @Transactional
    public void eraseAllOf(UUID userId) {
        workouts.deleteByUserId(userId);
    }

    private RecordedWorkout assessed(UUID userId, UUID workoutId) {
        return workouts
                .findById(workoutId)
                .filter(workout -> workout.getUserId().equals(userId))
                .filter(workout -> workout.getStatus() != RecordedStatus.UNASSESSED)
                // The decision overtook the assessment it is about. Failing has the event handed in again.
                .orElseThrow(() ->
                        new IllegalStateException("Workout %s is not known to records yet.".formatted(workoutId)));
    }
}

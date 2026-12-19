package com.heroweight.training.workout;

import com.heroweight.identity.CurrentUser;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.training.LoggedSet;
import com.heroweight.training.WorkoutDeleted;
import com.heroweight.training.WorkoutFinished;
import com.heroweight.training.catalog.Catalog;
import com.heroweight.training.config.TrainingProperties;
import com.heroweight.training.workout.WorkoutDtos.DoneSet;
import com.heroweight.training.workout.WorkoutDtos.LastSets;
import com.heroweight.training.workout.WorkoutDtos.SaveWorkoutRequest;
import com.heroweight.training.workout.WorkoutDtos.SetBody;
import com.heroweight.training.workout.WorkoutDtos.WorkoutPage;
import com.heroweight.training.workout.WorkoutDtos.WorkoutResponse;
import com.heroweight.training.workout.WorkoutDtos.WorkoutSummary;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Workouts as the phone reports them. The phone owns a workout until it is finished: it sends the
 * whole workout whenever something changed, and the backend makes its copy match. Every write can be
 * repeated. A finished workout is final, so a repeat of it changes nothing; all that can still happen
 * to it is that the player deletes it.
 */
@Service
public class WorkoutService {

    private static final Logger log = LoggerFactory.getLogger(WorkoutService.class);

    static final int MAX_PAGE_SIZE = 50;

    private final WorkoutRepository workouts;
    private final WorkoutSetRepository sets;
    private final Catalog catalog;
    private final IdLocks locks;
    private final TrainingProperties properties;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    WorkoutService(
            WorkoutRepository workouts,
            WorkoutSetRepository sets,
            Catalog catalog,
            IdLocks locks,
            TrainingProperties properties,
            ApplicationEventPublisher events,
            Clock clock) {
        this.workouts = workouts;
        this.sets = sets;
        this.catalog = catalog;
        this.locks = locks;
        this.properties = properties;
        this.events = events;
        this.clock = clock;
    }

    /** Creates the workout with this id or brings it up to date, and returns what is stored. */
    @Transactional
    WorkoutResponse save(CurrentUser caller, UUID id, SaveWorkoutRequest request) {
        locks.lock(id);
        Optional<Workout> existing = workouts.findById(id);
        if (existing.isPresent() && !existing.get().getUserId().equals(caller.userId())) {
            throw idInUse();
        }
        if (existing.isPresent() && existing.get().isFinished()) {
            // The phone did not get the answer to its last write, or is sending it again to be sure.
            return toResponse(existing.get(), sets.findByWorkoutIdOrderByPosition(id));
        }
        Map<UUID, Catalog.Entry> exercises = check(request);

        Instant now = clock.instant();
        Workout workout = existing.orElseGet(() -> new Workout(id, caller.userId(), now));
        workout.update(
                request.planId(),
                request.name() == null ? null : request.name().strip(),
                request.startedAt(),
                request.finishedAt(),
                request.sets().size(),
                volumeOf(request.sets()),
                now);
        // The workout goes first: its sets point at it.
        workouts.save(workout);
        List<WorkoutSet> stored = storeSets(id, request.sets(), now);

        if (workout.isFinished()) {
            events.publishEvent(new WorkoutFinished(
                    id,
                    caller.userId(),
                    workout.getStartedAt(),
                    workout.getFinishedAt(),
                    now,
                    describe(request.sets(), exercises)));
            log.atInfo()
                    .addKeyValue("workoutId", id)
                    .addKeyValue("sets", stored.size())
                    .log("workout finished");
        }
        return toResponse(workout, stored);
    }

    @Transactional(readOnly = true)
    WorkoutResponse get(CurrentUser caller, UUID id) {
        Workout workout = workouts.findById(id)
                .filter(found -> found.getUserId().equals(caller.userId()))
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "workout_not_found", "No such workout."));
        return toResponse(workout, sets.findByWorkoutIdOrderByPosition(id));
    }

    /** Finished workouts, newest first, a page at a time. */
    @Transactional(readOnly = true)
    WorkoutPage history(CurrentUser caller, String cursor, int limit) {
        int size = Math.clamp(limit, 1, MAX_PAGE_SIZE);
        // One more than asked for, to know whether there is a next page.
        Limit fetch = Limit.of(size + 1);
        List<Workout> found;
        if (cursor == null) {
            found = workouts.findHistory(caller.userId(), fetch);
        } else {
            Cursor after = Cursor.parse(cursor);
            found = workouts.findHistoryAfter(caller.userId(), after.finishedAt(), after.id(), fetch);
        }

        boolean more = found.size() > size;
        List<Workout> page = more ? found.subList(0, size) : found;
        List<WorkoutSummary> items = page.stream()
                .map(workout -> new WorkoutSummary(
                        workout.getId(),
                        workout.getName(),
                        workout.getStartedAt(),
                        workout.getFinishedAt(),
                        workout.getSetCount(),
                        workout.getVolumeKg()))
                .toList();
        Workout last = more ? page.getLast() : null;
        return new WorkoutPage(
                items, last == null ? null : new Cursor(last.getFinishedAt(), last.getId()).encode());
    }

    /** Every exercise the player has done, with the sets of the finished workout that had it last. */
    @Transactional(readOnly = true)
    List<LastSets> lastSets(CurrentUser caller) {
        Map<UUID, List<DoneSet>> byExercise = sets.findLastOfEveryExercise(caller.userId()).stream()
                .collect(Collectors.groupingBy(
                        WorkoutSet::getExerciseId,
                        LinkedHashMap::new,
                        Collectors.mapping(
                                set -> new DoneSet(set.getReps(), set.getWeightKg(), set.getDurationSeconds()),
                                Collectors.toList())));
        return byExercise.entrySet().stream()
                .map(exercise -> new LastSets(exercise.getKey(), exercise.getValue()))
                .toList();
    }

    /**
     * Removes a workout for good: one that is being logged is thrown away, a finished one is deleted
     * from the history, and the other modules are told so they can take back what it earned. A
     * workout that is already gone is fine.
     */
    @Transactional
    void delete(CurrentUser caller, UUID id) {
        locks.lock(id);
        Optional<Workout> found =
                workouts.findById(id).filter(workout -> workout.getUserId().equals(caller.userId()));
        if (found.isEmpty()) {
            return;
        }
        delete(List.of(found.get()));
        if (found.get().isFinished()) {
            events.publishEvent(new WorkoutDeleted(id, caller.userId()));
            log.atInfo().addKeyValue("workoutId", id).log("finished workout deleted");
        }
    }

    /** Removes every workout of a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        delete(workouts.findByUserId(userId));
    }

    /**
     * Removes workouts that were started, never finished and not heard from for the retention period.
     * A phone that still has one sends it again, and it is stored again. Returns how many went.
     */
    @Transactional
    public int removeAbandoned() {
        Instant cutoff = clock.instant().minus(properties.abandonedWorkoutRetention());
        List<Workout> abandoned = workouts.findByFinishedAtIsNullAndUpdatedAtBefore(cutoff);
        delete(abandoned);
        return abandoned.size();
    }

    private void delete(List<Workout> gone) {
        if (gone.isEmpty()) {
            return;
        }
        sets.deleteByWorkoutIdIn(gone.stream().map(Workout::getId).toList());
        workouts.deleteAllInBatch(gone);
    }

    /**
     * What must hold for the request as a whole; single values were checked on the way in. Returns
     * the exercises of its sets, by id.
     */
    private Map<UUID, Catalog.Entry> check(SaveWorkoutRequest request) {
        if (request.finishedAt() != null) {
            if (request.finishedAt().isBefore(request.startedAt())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST, "invalid_times", "A workout cannot end before it starts.");
            }
            if (request.sets().isEmpty()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST, "empty_workout", "Log at least one set before you finish.");
            }
        }

        Set<UUID> ids = new HashSet<>();
        Map<UUID, Catalog.Entry> exercises =
                catalog.require(request.sets().stream().map(SetBody::exerciseId).toList());
        for (SetBody set : request.sets()) {
            if (!ids.add(set.id())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_set", "Two sets have the same id.");
            }
            Catalog.Entry exercise = exercises.get(set.exerciseId());
            String missing =
                    switch (exercise.kind()) {
                        case WEIGHTS ->
                            set.reps() == null || set.weightKg() == null || set.durationSeconds() != null
                                    ? "reps and a weight"
                                    : null;
                        case BODYWEIGHT ->
                            set.reps() == null || set.durationSeconds() != null ? "reps" : null;
                        case HOLD -> set.durationSeconds() == null || set.reps() != null ? "a time" : null;
                    };
            if (missing != null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "invalid_set",
                        "A set of %s is logged with %s.".formatted(exercise.name(), missing));
            }
            String beyond = beyondBounds(set, exercise);
            if (beyond != null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "out_of_bounds",
                        "A set of %s cannot be more than %s.".formatted(exercise.name(), beyond));
            }
        }
        return exercises;
    }

    /**
     * The bound of its exercise that a set goes beyond, in words, or null when it is within all of
     * them. The app checks the same bounds before a set is logged, so this only speaks up for a
     * phone whose copy of the catalog is older than the bound.
     */
    private static String beyondBounds(SetBody set, Catalog.Entry exercise) {
        if (set.weightKg() != null && set.weightKg().compareTo(exercise.maxWeightKg()) > 0) {
            return exercise.maxWeightKg().stripTrailingZeros().toPlainString() + " kg";
        }
        if (set.reps() != null && exercise.maxReps() != null && set.reps() > exercise.maxReps()) {
            return exercise.maxReps() + " reps";
        }
        if (set.durationSeconds() != null
                && exercise.maxSeconds() != null
                && set.durationSeconds() > exercise.maxSeconds()) {
            return exercise.maxSeconds() + " seconds";
        }
        return null;
    }

    /** The sets as other modules get to see them: with the kind and the skill of their exercise. */
    private static List<LoggedSet> describe(List<SetBody> sets, Map<UUID, Catalog.Entry> exercises) {
        return sets.stream()
                .map(set -> {
                    Catalog.Entry exercise = exercises.get(set.exerciseId());
                    return new LoggedSet(
                            set.exerciseId(),
                            exercise.name(),
                            exercise.kind(),
                            exercise.skill(),
                            set.reps(),
                            set.weightKg(),
                            set.durationSeconds(),
                            set.performedAt());
                })
                .toList();
    }

    /**
     * Makes the stored sets of a workout match the ones sent: new ones are added, known ones updated
     * and moved, the rest removed. A set keeps the time it was first received.
     */
    private List<WorkoutSet> storeSets(UUID workoutId, List<SetBody> sent, Instant now) {
        Map<UUID, WorkoutSet> known = sets.findByWorkoutIdOrderByPosition(workoutId).stream()
                .collect(Collectors.toMap(WorkoutSet::getId, Function.identity()));

        List<UUID> unknown = sent.stream().map(SetBody::id).filter(id -> !known.containsKey(id)).toList();
        if (!unknown.isEmpty() && !sets.findAllById(unknown).isEmpty()) {
            // The id belongs to a set of another workout.
            throw idInUse();
        }

        List<WorkoutSet> stored = new ArrayList<>(sent.size());
        for (int position = 0; position < sent.size(); position++) {
            SetBody body = sent.get(position);
            WorkoutSet set = known.remove(body.id());
            if (set == null) {
                set = new WorkoutSet(body.id(), workoutId, now);
            }
            set.update(
                    position, body.exerciseId(), body.reps(), body.weightKg(), body.durationSeconds(), body.performedAt());
            stored.add(sets.save(set));
        }
        sets.deleteAll(known.values());
        return stored;
    }

    private static BigDecimal volumeOf(List<SetBody> sets) {
        return sets.stream()
                .filter(set -> set.reps() != null && set.weightKg() != null)
                .map(set -> set.weightKg().multiply(BigDecimal.valueOf(set.reps())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static WorkoutResponse toResponse(Workout workout, List<WorkoutSet> sets) {
        List<SetBody> bodies = sets.stream()
                .map(set -> new SetBody(
                        set.getId(),
                        set.getExerciseId(),
                        set.getReps(),
                        set.getWeightKg(),
                        set.getDurationSeconds(),
                        set.getPerformedAt()))
                .toList();
        return new WorkoutResponse(
                workout.getId(),
                workout.getPlanId(),
                workout.getName(),
                workout.getStartedAt(),
                workout.getFinishedAt(),
                bodies,
                workout.getSetCount(),
                workout.getVolumeKg());
    }

    private static ApiException idInUse() {
        return new ApiException(HttpStatus.CONFLICT, "id_in_use", "That id is already in use.");
    }

    /** Where a page of the history ended. It travels to the app and back as an opaque string. */
    private record Cursor(Instant finishedAt, UUID id) {

        String encode() {
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString((finishedAt + "_" + id).getBytes(StandardCharsets.UTF_8));
        }

        static Cursor parse(String cursor) {
            try {
                String[] parts = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8).split("_");
                if (parts.length == 2) {
                    return new Cursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
                }
            } catch (RuntimeException e) {
                // Falls through to the refusal below.
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_cursor", "That page does not exist.");
        }
    }
}

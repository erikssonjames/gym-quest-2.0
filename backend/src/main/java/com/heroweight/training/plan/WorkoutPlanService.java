package com.heroweight.training.plan;

import com.heroweight.identity.CurrentUser;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.training.catalog.Catalog;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.plan.WorkoutPlanDtos.PlanExerciseBody;
import com.heroweight.training.plan.WorkoutPlanDtos.SavePlanRequest;
import com.heroweight.training.plan.WorkoutPlanDtos.WorkoutPlanResponse;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The workouts a player has planned. Saving and deleting can be repeated safely. */
@Service
public class WorkoutPlanService {

    /** More than anyone plans by hand; a limit so that one account cannot fill the table. */
    static final int MAX_PLANS = 100;

    private final WorkoutPlanRepository plans;
    private final Catalog catalog;
    private final IdLocks locks;
    private final Clock clock;

    WorkoutPlanService(WorkoutPlanRepository plans, Catalog catalog, IdLocks locks, Clock clock) {
        this.plans = plans;
        this.catalog = catalog;
        this.locks = locks;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<WorkoutPlanResponse> list(CurrentUser caller) {
        return plans.findByUserId(caller.userId()).stream()
                .sorted(Comparator.comparing(WorkoutPlan::getName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(WorkoutPlan::getId))
                .map(WorkoutPlanService::toResponse)
                .toList();
    }

    /** Creates the plan with this id, or replaces it. Sending the same plan twice changes nothing. */
    @Transactional
    WorkoutPlanResponse save(CurrentUser caller, UUID id, SavePlanRequest request) {
        locks.lock(id);
        checkAgainstCatalog(request.exercises());

        Optional<WorkoutPlan> existing = plans.findById(id);
        if (existing.isPresent() && !existing.get().getUserId().equals(caller.userId())) {
            throw new ApiException(HttpStatus.CONFLICT, "id_in_use", "That id is already in use.");
        }
        if (existing.isEmpty() && plans.countByUserId(caller.userId()) >= MAX_PLANS) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "too_many_plans", "Delete a workout before you plan another.");
        }

        WorkoutPlan plan = existing.orElseGet(() -> new WorkoutPlan(id, caller.userId(), clock.instant()));
        List<PlanExercise> exercises = request.exercises().stream()
                .map(body ->
                        new PlanExercise(body.exerciseId(), body.targetSets(), body.targetReps(), body.targetSeconds()))
                .toList();
        plan.replace(request.name().strip(), exercises, clock.instant());
        return toResponse(plans.save(plan));
    }

    /** Deleting a plan that is already gone is fine: the phone may be repeating itself. */
    @Transactional
    void delete(CurrentUser caller, UUID id) {
        plans.findById(id)
                .filter(plan -> plan.getUserId().equals(caller.userId()))
                .ifPresent(plans::delete);
    }

    /** Removes everything a user planned, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        plans.deleteAll(plans.findByUserId(userId));
    }

    private void checkAgainstCatalog(List<PlanExerciseBody> exercises) {
        Map<UUID, Catalog.Entry> known = catalog.require(
                exercises.stream().map(PlanExerciseBody::exerciseId).toList());
        for (PlanExerciseBody body : exercises) {
            Catalog.Entry exercise = known.get(body.exerciseId());
            boolean hold = exercise.kind() == ExerciseKind.HOLD;
            if (hold ? body.targetReps() != null : body.targetSeconds() != null) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "invalid_plan",
                        hold
                                ? "%s is held for a time, not done for reps.".formatted(exercise.name())
                                : "%s is done for reps, not held for a time.".formatted(exercise.name()));
            }
        }
    }

    private static WorkoutPlanResponse toResponse(WorkoutPlan plan) {
        List<PlanExerciseBody> exercises = plan.getExercises().stream()
                .map(exercise -> new PlanExerciseBody(
                        exercise.exerciseId(), exercise.targetSets(), exercise.targetReps(), exercise.targetSeconds()))
                .toList();
        return new WorkoutPlanResponse(plan.getId(), plan.getName(), exercises, plan.getUpdatedAt());
    }
}

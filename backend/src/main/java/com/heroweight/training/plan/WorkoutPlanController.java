package com.heroweight.training.plan;

import com.heroweight.identity.CurrentUser;
import com.heroweight.training.plan.WorkoutPlanDtos.SavePlanRequest;
import com.heroweight.training.plan.WorkoutPlanDtos.WorkoutPlanResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The workouts the signed-in user has planned. */
@RestController
@RequestMapping("/api/v1/workout-plans")
@Tag(name = "training")
@SecurityRequirement(name = "accessToken")
class WorkoutPlanController {

    private final WorkoutPlanService plans;

    WorkoutPlanController(WorkoutPlanService plans) {
        this.plans = plans;
    }

    @GetMapping
    @Operation(operationId = "listWorkoutPlans", summary = "The workouts the user has planned, by name")
    List<WorkoutPlanResponse> list(@AuthenticationPrincipal CurrentUser caller) {
        return plans.list(caller);
    }

    @PutMapping("/{planId}")
    @Operation(
            operationId = "saveWorkoutPlan",
            summary = "Create a planned workout, or replace it",
            description = "The id is chosen by the app (UUIDv7). Sending the same plan again changes nothing.")
    WorkoutPlanResponse save(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID planId,
            @Valid @RequestBody SavePlanRequest request) {
        return plans.save(caller, planId, request);
    }

    @DeleteMapping("/{planId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteWorkoutPlan",
            summary = "Delete a planned workout",
            description = "Succeeds when the plan is already gone. Workouts done from it stay.")
    void delete(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID planId) {
        plans.delete(caller, planId);
    }
}

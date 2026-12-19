package com.heroweight.training.plan;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the planned-workout endpoints. */
final class WorkoutPlanDtos {

    private WorkoutPlanDtos() {}

    @Schema(name = "PlanExercise")
    record PlanExerciseBody(
            @NotNull UUID exerciseId,
            @NotNull @Min(1) @Max(20) Integer targetSets,
            @Schema(description = "Reps per set. Not for holds.") @Min(1) @Max(1000) Integer targetReps,
            @Schema(description = "Seconds per set. Only for holds.") @Min(1) @Max(86400) Integer targetSeconds) {}

    @Schema(name = "SaveWorkoutPlanRequest")
    record SavePlanRequest(
            @NotBlank @Size(max = 60) String name,
            @NotEmpty @Size(max = 30) List<@Valid @NotNull PlanExerciseBody> exercises) {}

    @Schema(name = "WorkoutPlan")
    record WorkoutPlanResponse(
            @NotNull UUID id,
            @NotNull String name,
            @NotNull List<PlanExerciseBody> exercises,
            @NotNull Instant updatedAt) {}
}

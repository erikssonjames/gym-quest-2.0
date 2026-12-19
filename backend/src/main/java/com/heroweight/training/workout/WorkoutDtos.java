package com.heroweight.training.workout;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the workout endpoints. */
final class WorkoutDtos {

    private WorkoutDtos() {}

    /**
     * The widest values a set of any exercise can have. Each exercise has bounds of its own inside
     * these, which {@link WorkoutService} checks; what is believable for one person is the integrity
     * module's business.
     */
    static final int MAX_REPS = 1000;

    static final String MAX_WEIGHT_KG = "1000";
    static final int MAX_DURATION_SECONDS = 86400;

    @Schema(
            name = "WorkoutSet",
            description = "One set. Weights exercises need reps and weightKg; bodyweight exercises need reps, "
                    + "and weightKg is weight added; holds need durationSeconds, and weightKg is weight added.")
    record SetBody(
            @Schema(description = "Chosen by the app (UUIDv7).") @NotNull UUID id,
            @NotNull UUID exerciseId,
            @Min(1) @Max(MAX_REPS) Integer reps,
            @DecimalMin("0") @DecimalMax(MAX_WEIGHT_KG) @Digits(integer = 4, fraction = 2) BigDecimal weightKg,
            @Min(1) @Max(MAX_DURATION_SECONDS) Integer durationSeconds,
            @Schema(description = "When the set was done, by the phone's clock.") @NotNull Instant performedAt) {}

    @Schema(
            name = "SaveWorkoutRequest",
            description = "The whole workout as the phone has it. Sets that are no longer listed are removed.")
    record SaveWorkoutRequest(
            @Schema(description = "The planned workout this one follows, if any.") UUID planId,
            @Schema(description = "The name of that plan when the workout started. Left out for a freestyle session.")
                    @Size(min = 1, max = 60)
                    String name,
            @NotNull Instant startedAt,
            @Schema(description = "Set once the workout is over. From then on it no longer changes.")
                    Instant finishedAt,
            @Schema(description = "In the order they were done.") @NotNull @Size(max = 300)
                    List<@Valid @NotNull SetBody> sets) {}

    @Schema(name = "Workout")
    record WorkoutResponse(
            @NotNull UUID id,
            UUID planId,
            String name,
            @NotNull Instant startedAt,
            Instant finishedAt,
            @NotNull List<SetBody> sets,
            @Schema(requiredMode = RequiredMode.REQUIRED) int setCount,
            @Schema(description = "Weight times reps, added up over the sets that have both.") @NotNull
                    BigDecimal volumeKg) {}

    @Schema(name = "WorkoutSummary", description = "A finished workout as a line in the history.")
    record WorkoutSummary(
            @NotNull UUID id,
            String name,
            @NotNull Instant startedAt,
            @NotNull Instant finishedAt,
            @Schema(requiredMode = RequiredMode.REQUIRED) int setCount,
            @NotNull BigDecimal volumeKg) {}

    @Schema(name = "DoneSet", description = "What one set was, without when it was done.")
    record DoneSet(Integer reps, BigDecimal weightKg, Integer durationSeconds) {}

    @Schema(name = "LastSets", description = "One exercise as the player did it the last time.")
    record LastSets(
            @NotNull UUID exerciseId,
            @Schema(description = "In the order they were done.") @NotNull List<DoneSet> sets) {}

    @Schema(name = "WorkoutPage")
    record WorkoutPage(
            @NotNull List<WorkoutSummary> items,
            @Schema(description = "Pass as `cursor` to get the next page. Missing on the last page.")
                    String nextCursor) {}
}

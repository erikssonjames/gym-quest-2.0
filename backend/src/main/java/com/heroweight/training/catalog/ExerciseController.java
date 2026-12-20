package com.heroweight.training.catalog;

import com.heroweight.training.Equipment;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.MuscleGroup;
import com.heroweight.training.Skill;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/exercises")
@Tag(name = "training")
@SecurityRequirement(name = "accessToken")
class ExerciseController {

    @Schema(name = "Exercise")
    record ExerciseResponse(
            @NotNull UUID id,
            @Schema(description = "A stable name for the exercise, e.g. \"bench-press\".") @NotNull String slug,
            @NotNull String name,
            @Schema(description = "What a set records: WEIGHTS weight and reps, BODYWEIGHT reps, HOLD seconds.")
                    @NotNull
                    ExerciseKind kind,
            @NotNull MuscleGroup muscleGroup,
            @Schema(description = "The skill a set of it trains, and earns XP in.") @NotNull Skill skill,
            @NotNull Equipment equipment,
            @Schema(
                            description = "The most one set can weigh, in kg; for bodyweight exercises and holds, the "
                                    + "most that can be added. A set beyond a bound is refused.")
                    @NotNull
                    BigDecimal maxWeightKg,
            @Schema(description = "The most reps one set can have. Missing for holds.") Integer maxReps,
            @Schema(description = "The longest one hold can last, in seconds. Missing for everything but holds.")
                    Integer maxSeconds,
            @Schema(
                            description = "No longer offered for new sets. Still listed, to name the sets logged with it.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean retired) {}

    private final Catalog catalog;

    ExerciseController(Catalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    @Operation(
            operationId = "listExercises",
            summary = "The exercise catalog",
            description = "Every exercise, by name. The app keeps a copy so a workout can be logged offline.")
    List<ExerciseResponse> list() {
        return catalog.all().stream()
                .map(entry -> new ExerciseResponse(
                        entry.id(),
                        entry.slug(),
                        entry.name(),
                        entry.kind(),
                        entry.muscleGroup(),
                        entry.skill(),
                        entry.equipment(),
                        entry.maxWeightKg(),
                        entry.maxReps(),
                        entry.maxSeconds(),
                        entry.retired()))
                .toList();
    }
}

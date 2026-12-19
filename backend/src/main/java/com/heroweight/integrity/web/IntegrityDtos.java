package com.heroweight.integrity.web;

import com.heroweight.integrity.Logging;
import com.heroweight.integrity.assessment.AssessmentStatus;
import com.heroweight.integrity.assessment.Assessments;
import com.heroweight.integrity.assessment.FlagRule;
import com.heroweight.integrity.assessment.Severity;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the integrity endpoints. */
final class IntegrityDtos {

    private IntegrityDtos() {}

    @Schema(name = "WorkoutNote", description = "One thing the plausibility rules noted about a workout.")
    record NoteResponse(
            @Schema(description = "The rule that noted it, e.g. HURRIED or LOAD_JUMP.") @NotNull FlagRule rule,
            @Schema(description = "INFO says how the workout was counted. WARNING and SEVERE are about its numbers.")
                    @NotNull
                    Severity severity,
            @Schema(description = "A sentence to show as it is.") @NotNull String message) {

        static NoteResponse of(Assessments.Note note) {
            return new NoteResponse(note.rule(), note.severity(), note.message());
        }
    }

    @Schema(name = "WorkoutCheck", description = "What the plausibility rules made of one finished workout.")
    record CheckResponse(
            @NotNull UUID workoutId,
            @Schema(
                            description = "CLEAR: nothing noted. FLAGGED: something noted, paid all the same. HELD: the "
                                    + "XP waits for a review. APPROVED, REJECTED: what the review decided. REVOKED: "
                                    + "the workout was paid and a reviewer took the XP back; the player's sanctions "
                                    + "say why.")
                    @NotNull
                    AssessmentStatus status,
            @Schema(description = "LIVE pays in full, AFTERWARDS less, TOO_LATE nothing.") @NotNull Logging logging,
            @Schema(description = "Empty for a workout nothing was noted about.") @NotNull List<NoteResponse> notes) {}

    @Schema(name = "PlayerRecord", description = "How a player has fared with the plausibility rules.")
    record PlayerRecordResponse(
            @Schema(
                            description = "The trust score of the player, from 0 to 100. Everyone starts at 50.",
                            requiredMode = RequiredMode.REQUIRED)
                    int trust,
            @Schema(description = "Their latest workouts that still stand, the latest first.") @NotNull
                    List<AssessedWorkoutResponse> workouts) {}

    @Schema(name = "AssessedWorkout", description = "One workout of a player, as a reviewer reads it.")
    record AssessedWorkoutResponse(
            @NotNull UUID workoutId,
            @Schema(description = "When the workout counts as done.") @NotNull Instant occurredAt,
            @Schema(requiredMode = RequiredMode.REQUIRED) int setCount,
            @NotNull BigDecimal volumeKg,
            @Schema(description = "Only a workout that is CLEAR, FLAGGED or APPROVED was paid, and can have its XP taken back.")
                    @NotNull
                    AssessmentStatus status,
            @NotNull Logging logging,
            @NotNull List<NoteResponse> notes) {}
}

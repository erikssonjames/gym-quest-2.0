package com.gymquest.integrity.web;

import com.gymquest.integrity.Logging;
import com.gymquest.integrity.assessment.AssessmentStatus;
import com.gymquest.integrity.assessment.Assessments;
import com.gymquest.integrity.assessment.FlagRule;
import com.gymquest.integrity.assessment.Severity;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
                                    + "XP waits for a review. APPROVED, REJECTED: what the review decided.")
                    @NotNull
                    AssessmentStatus status,
            @Schema(description = "LIVE pays in full, AFTERWARDS less, TOO_LATE nothing.") @NotNull Logging logging,
            @Schema(description = "Empty for a workout nothing was noted about.") @NotNull List<NoteResponse> notes) {}

    @Schema(name = "Hold", description = "A workout whose XP waits for a reviewer.")
    record HoldResponse(
            @NotNull UUID workoutId,
            @NotNull UUID userId,
            @Schema(description = "The name the player goes by. Missing while they have not picked one.") String username,
            @Schema(description = "When the workout counts as done.") @NotNull Instant occurredAt,
            @Schema(description = "Since when the XP has been held.") @NotNull Instant heldSince,
            @Schema(requiredMode = RequiredMode.REQUIRED) int setCount,
            @NotNull BigDecimal volumeKg,
            @Schema(
                            description = "The trust score of the player, from 0 to 100. Everyone starts at 50.",
                            requiredMode = RequiredMode.REQUIRED)
                    int trust,
            @NotNull List<NoteResponse> notes) {}

    @Schema(name = "HoldDecision")
    record DecisionRequest(
            @Schema(description = "True pays the held XP, false turns it down for good.") @NotNull Boolean approved,
            @Schema(description = "Why, for whoever looks at the hold later.") @Size(max = 500) String note) {}
}

package com.heroweight.coach.web;

import com.heroweight.coach.ai.Goal;
import com.heroweight.coach.draft.CoachDesk;
import com.heroweight.coach.draft.CoachDraft;
import com.heroweight.coach.draft.DraftProblem;
import com.heroweight.coach.draft.DraftRequest;
import com.heroweight.coach.draft.DraftStatus;
import com.heroweight.coach.draft.Proposal;
import com.heroweight.training.Equipment;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The request and response bodies of the coach endpoints. */
final class CoachDtos {

    private CoachDtos() {}

    @Schema(name = "CoachState")
    record StateResponse(
            @Schema(description = "Whether the app offers this player to build workouts with AI.") @NotNull
                    Boolean available,
            @Schema(description = "Whether they agreed to their request being sent to the AI.") @NotNull
                    Boolean consented,
            @Schema(description = "Whether the tries come back with time, as they do with Plus and Plus Max.")
                    @NotNull
                    Boolean renews,
            @Schema(description = "How many workouts they can have built: within 30 days when they renew, otherwise ever.")
                    @NotNull
                    Integer tries,
            @NotNull Integer triesLeft,
            @Schema(description = "When none is left of tries that renew: when there is one again.") Instant nextTryAt,
            @Schema(description = "The last draft there is something to see of.") DraftResponse latest) {

        static StateResponse of(CoachDesk.State state) {
            return new StateResponse(
                    state.available(),
                    state.consented(),
                    state.renews(),
                    state.tries(),
                    state.triesLeft(),
                    state.nextTryAt(),
                    state.latest().map(DraftResponse::of).orElse(null));
        }
    }

    @Schema(name = "BuildWorkoutRequest")
    record BuildRequest(
            @NotNull Goal goal,
            @NotNull @Min(10) @Max(180) Integer minutes,
            @Schema(description = "What there is to train with. Nothing or an empty list is everything. What "
                            + "needs no equipment can always be picked.")
                    @Size(max = 7)
                    List<@NotNull Equipment> equipment,
            @Schema(description = "The player's own words.") @Size(max = 300) String wish,
            @Schema(description = "The draft to change, for another version of it.") UUID changes) {

        DraftRequest toRequest() {
            return new DraftRequest(
                    goal,
                    minutes,
                    equipment == null ? List.of() : equipment.stream().distinct().toList(),
                    wish == null || wish.isBlank() ? null : wish.strip(),
                    changes);
        }
    }

    @Schema(name = "WorkoutDraft")
    record DraftResponse(
            @NotNull UUID id,
            @NotNull DraftStatus status,
            @Schema(description = "Why there is no workout, when it failed.") DraftProblem problem,
            @Schema(description = "The workout, when it is ready.") ProposalBody workout,
            @Schema(description = "What was asked for, to ask for another version of it.") Asked asked,
            @NotNull Instant createdAt) {

        static DraftResponse of(CoachDraft draft) {
            return new DraftResponse(
                    draft.getId(),
                    draft.getStatus(),
                    draft.getProblem(),
                    ProposalBody.of(draft.proposal()),
                    Asked.of(draft.request()),
                    draft.getCreatedAt());
        }
    }

    @Schema(name = "AskedWorkout")
    record Asked(@NotNull Goal goal, @NotNull Integer minutes, @NotNull List<Equipment> equipment) {

        static Asked of(DraftRequest request) {
            return request == null ? null : new Asked(request.goal(), request.minutes(), request.equipment());
        }
    }

    @Schema(name = "ProposedWorkout")
    record ProposalBody(
            @NotNull String name,
            @Schema(description = "Why it looks the way it does, in the AI's words.") @NotNull String why,
            @NotNull List<ProposedExercise> exercises) {

        static ProposalBody of(Proposal proposal) {
            return proposal == null
                    ? null
                    : new ProposalBody(
                            proposal.name(),
                            proposal.why(),
                            proposal.exercises().stream()
                                    .map(line -> new ProposedExercise(
                                            line.exerciseId(),
                                            line.targetSets(),
                                            line.targetReps(),
                                            line.targetSeconds()))
                                    .toList());
        }
    }

    @Schema(name = "ProposedExercise")
    record ProposedExercise(
            @NotNull UUID exerciseId,
            @NotNull Integer targetSets,
            @Schema(description = "Reps per set. Not for holds.") Integer targetReps,
            @Schema(description = "Seconds per set. Only for holds.") Integer targetSeconds) {}
}

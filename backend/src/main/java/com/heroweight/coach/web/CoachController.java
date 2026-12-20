package com.heroweight.coach.web;

import com.heroweight.coach.draft.CoachDesk;
import com.heroweight.coach.web.CoachDtos.BuildRequest;
import com.heroweight.coach.web.CoachDtos.DraftResponse;
import com.heroweight.coach.web.CoachDtos.StateResponse;
import com.heroweight.identity.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Workouts built with AI. A draft is a proposal: saving it as a plan is the player's own doing. */
@RestController
@RequestMapping("/api/v1/coach")
@Tag(name = "coach")
@SecurityRequirement(name = "accessToken")
class CoachController {

    private final CoachDesk desk;

    CoachController(CoachDesk desk) {
        this.desk = desk;
    }

    @GetMapping
    @Operation(operationId = "getCoach", summary = "Whether the player can have a workout built with AI")
    StateResponse state(@AuthenticationPrincipal CurrentUser caller) {
        return StateResponse.of(desk.stateOf(caller.userId()));
    }

    @PutMapping("/consent")
    @Operation(
            operationId = "agreeToAi",
            summary = "Agree to sending a request, and what was trained lately, to the AI")
    StateResponse agree(@AuthenticationPrincipal CurrentUser caller) {
        desk.agree(caller.userId());
        return StateResponse.of(desk.stateOf(caller.userId()));
    }

    @DeleteMapping("/consent")
    @Operation(
            operationId = "withdrawFromAi",
            summary = "Take that back",
            description = "What was asked and proposed is removed as well.")
    StateResponse withdraw(@AuthenticationPrincipal CurrentUser caller) {
        desk.withdraw(caller.userId());
        return StateResponse.of(desk.stateOf(caller.userId()));
    }

    @PutMapping("/drafts/{id}")
    @Operation(
            operationId = "buildWorkout",
            summary = "Ask the AI for a workout",
            description = "Answers at once with a draft that is `WORKING`; ask for it until it is not. The id is "
                    + "made by the caller, and sending the same one again starts nothing new. Refused with "
                    + "`ai_consent_required` (403), `membership_required` (402) when the free tries are used, "
                    + "`no_tries_left` or `slow_down` (429), and `coach_busy` or `coach_unavailable` (503).")
    DraftResponse build(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID id,
            @Valid @RequestBody BuildRequest request) {
        return DraftResponse.of(desk.start(caller.userId(), id, request.toRequest()));
    }

    @GetMapping("/drafts/{id}")
    @Operation(operationId = "getWorkoutDraft", summary = "A workout the AI is building or has built")
    DraftResponse draft(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID id) {
        return DraftResponse.of(desk.get(caller.userId(), id));
    }
}

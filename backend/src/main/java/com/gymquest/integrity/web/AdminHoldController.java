package com.gymquest.integrity.web;

import com.gymquest.identity.CurrentUser;
import com.gymquest.integrity.assessment.Assessments;
import com.gymquest.integrity.web.IntegrityDtos.DecisionRequest;
import com.gymquest.integrity.web.IntegrityDtos.HoldResponse;
import com.gymquest.integrity.web.IntegrityDtos.NoteResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Held XP, for the people who decide about it. Everything under /api/v1/admin requires the admin role. */
@RestController
@RequestMapping("/api/v1/admin/integrity/holds")
@Tag(name = "admin")
@SecurityRequirement(name = "accessToken")
class AdminHoldController {

    private final Assessments assessments;

    AdminHoldController(Assessments assessments) {
        this.assessments = assessments;
    }

    @GetMapping
    @Operation(
            operationId = "listHolds",
            summary = "Workouts whose XP waits for a review",
            description = "The one that has waited longest first, 100 at most.")
    List<HoldResponse> list() {
        return assessments.openHolds().stream()
                .map(hold -> new HoldResponse(
                        hold.workoutId(),
                        hold.userId(),
                        hold.username(),
                        hold.occurredAt(),
                        hold.assessedAt(),
                        hold.setCount(),
                        hold.volumeKg(),
                        hold.trust(),
                        hold.notes().stream().map(NoteResponse::of).toList()))
                .toList();
    }

    @PutMapping("/{workoutId}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "decideHold",
            summary = "Pay held XP, or turn it down",
            description = "The decision is final and is stored with the reviewer. The XP follows a moment later. "
                    + "Sending the same decision again changes nothing; a hold that was decided otherwise, or "
                    + "whose workout the player deleted, answers `hold_closed`.")
    void decide(
            @AuthenticationPrincipal CurrentUser reviewer,
            @PathVariable UUID workoutId,
            @Valid @RequestBody DecisionRequest request) {
        assessments.decide(reviewer.userId(), workoutId, request.approved(), request.note());
    }
}

package com.heroweight.integrity.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.integrity.assessment.Assessments;
import com.heroweight.integrity.web.IntegrityDtos.CheckResponse;
import com.heroweight.integrity.web.IntegrityDtos.NoteResponse;
import com.heroweight.platform.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What the plausibility rules made of the signed-in player's own workouts. */
@RestController
@RequestMapping("/api/v1/integrity")
@Tag(name = "integrity")
@SecurityRequirement(name = "accessToken")
class IntegrityController {

    private final Assessments assessments;

    IntegrityController(Assessments assessments) {
        this.assessments = assessments;
    }

    @GetMapping("/workouts/{workoutId}")
    @Operation(
            operationId = "getWorkoutCheck",
            summary = "What the plausibility rules made of a workout",
            description = "Says why a workout paid less than usual, or why its XP is held. A finished workout is "
                    + "assessed a moment after it was stored; until then this answers `check_not_found`.")
    CheckResponse check(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID workoutId) {
        return assessments
                .check(caller.userId(), workoutId)
                .map(check -> new CheckResponse(
                        check.workoutId(),
                        check.status(),
                        check.logging(),
                        check.notes().stream().map(NoteResponse::of).toList()))
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "check_not_found", "That workout has not been looked at."));
    }
}

package com.heroweight.integrity.web;

import com.heroweight.integrity.assessment.Assessments;
import com.heroweight.integrity.web.IntegrityDtos.AssessedWorkoutResponse;
import com.heroweight.integrity.web.IntegrityDtos.NoteResponse;
import com.heroweight.integrity.web.IntegrityDtos.PlayerRecordResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * How a player has fared with the plausibility rules, for the people who review them. Held XP
 * itself is decided in the review queue. Everything under /api/v1/admin requires the admin role.
 */
@RestController
@RequestMapping("/api/v1/admin/integrity/players")
@Tag(name = "admin")
@SecurityRequirement(name = "accessToken")
class AdminPlayerController {

    private final Assessments assessments;

    AdminPlayerController(Assessments assessments) {
        this.assessments = assessments;
    }

    @GetMapping("/{userId}")
    @Operation(
            operationId = "getPlayerRecord",
            summary = "A player's trust score and their latest workouts",
            description = "The workouts that still stand, the latest first, 30 at most, each with what was noted "
                    + "about it. This is where a reviewer finds the workout whose XP to take back. A player "
                    + "nothing is known about has the trust score everyone starts with and no workouts.")
    PlayerRecordResponse record(@PathVariable UUID userId) {
        Assessments.PlayerRecord record = assessments.recordOf(userId);
        return new PlayerRecordResponse(
                record.trust(),
                record.workouts().stream()
                        .map(workout -> new AssessedWorkoutResponse(
                                workout.workoutId(),
                                workout.occurredAt(),
                                workout.setCount(),
                                workout.volumeKg(),
                                workout.status(),
                                workout.logging(),
                                workout.notes().stream().map(NoteResponse::of).toList()))
                        .toList());
    }
}

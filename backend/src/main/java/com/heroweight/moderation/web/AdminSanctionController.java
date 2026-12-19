package com.heroweight.moderation.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.moderation.sanction.Sanctions;
import com.heroweight.moderation.web.ModerationDtos.ImposeRequest;
import com.heroweight.moderation.web.ModerationDtos.LiftRequest;
import com.heroweight.moderation.web.ModerationDtos.SanctionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sanctions, for the people who impose them. Everything under /api/v1/admin requires the admin role. */
@RestController
@RequestMapping("/api/v1/admin/sanctions")
@Tag(name = "admin")
@SecurityRequirement(name = "accessToken")
class AdminSanctionController {

    private final Sanctions sanctions;

    AdminSanctionController(Sanctions sanctions) {
        this.sanctions = sanctions;
    }

    @GetMapping
    @Operation(
            operationId = "listSanctionsOfUser",
            summary = "Everything that was ever done about one player",
            description = "The latest first, lifted ones included.")
    List<SanctionResponse> list(@Parameter(description = "The player.") @RequestParam UUID userId) {
        return sanctions.of(userId).stream().map(SanctionResponse::of).toList();
    }

    @PutMapping("/{sanctionId}")
    @Operation(
            operationId = "imposeSanction",
            summary = "Sanction a player",
            description = "The app chooses the id (UUIDv7), so sending this twice imposes one sanction. What the "
                    + "sanction means follows a moment later: the XP of the workout is taken back, or the "
                    + "player's next access token says that they are banned. `already_sanctioned` when the "
                    + "player is already excluded or banned, or the workout's XP was taken back before.")
    SanctionResponse impose(
            @AuthenticationPrincipal CurrentUser reviewer,
            @PathVariable UUID sanctionId,
            @Valid @RequestBody ImposeRequest request) {
        return SanctionResponse.of(sanctions.impose(
                reviewer.userId(), sanctionId, request.userId(), request.kind(), request.workoutId(), request.reason()));
    }

    @PutMapping("/{sanctionId}/lifting")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "liftSanction",
            summary = "Lift a sanction",
            description = "What it took is given back a moment later. An appeal that is waiting counts as "
                    + "granted. Lifting twice changes nothing.")
    void lift(
            @AuthenticationPrincipal CurrentUser reviewer,
            @PathVariable UUID sanctionId,
            @Valid @RequestBody LiftRequest request) {
        sanctions.lift(reviewer.userId(), sanctionId, request.note());
    }
}

package com.heroweight.moderation.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.moderation.sanction.Sanctions;
import com.heroweight.moderation.web.ModerationDtos.AppealRequest;
import com.heroweight.moderation.web.ModerationDtos.SanctionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in player's own sanctions, and their appeal against each. A banned account can still
 * call these.
 */
@RestController
@RequestMapping("/api/v1/sanctions")
@Tag(name = "sanctions")
@SecurityRequirement(name = "accessToken")
class SanctionController {

    private final Sanctions sanctions;

    SanctionController(Sanctions sanctions) {
        this.sanctions = sanctions;
    }

    @GetMapping
    @Operation(
            operationId = "listSanctions",
            summary = "What was done about the player, and why",
            description = "The latest first, lifted ones included. Empty for nearly everyone.")
    List<SanctionResponse> list(@AuthenticationPrincipal CurrentUser caller) {
        return sanctions.of(caller.userId()).stream().map(SanctionResponse::of).toList();
    }

    @PutMapping("/{sanctionId}/appeal")
    @Operation(
            operationId = "appealSanction",
            summary = "Appeal against a sanction",
            description = "Once per sanction, and only while it is in place: `already_appealed`, "
                    + "`sanction_lifted`. A reviewer answers it; the answer shows up on the sanction.")
    SanctionResponse appeal(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID sanctionId,
            @Valid @RequestBody AppealRequest request) {
        return SanctionResponse.of(sanctions.appeal(caller.userId(), sanctionId, request.text()));
    }
}

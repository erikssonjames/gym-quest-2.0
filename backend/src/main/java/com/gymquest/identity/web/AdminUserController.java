package com.gymquest.identity.web;

import com.gymquest.identity.CurrentUser;
import com.gymquest.identity.web.AuthDtos.PlayerResponse;
import com.gymquest.identity.web.AuthDtos.SetRolesRequest;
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

/** Admin-only account management. Everything under /api/v1/admin requires the admin role. */
@RestController
@RequestMapping("/api/v1/admin/users")
@Tag(name = "admin")
@SecurityRequirement(name = "accessToken")
class AdminUserController {

    private final ProfileService profile;

    AdminUserController(ProfileService profile) {
        this.profile = profile;
    }

    @GetMapping
    @Operation(
            operationId = "findPlayers",
            summary = "Find players by the start of their username",
            description = "In the order of their names, 20 at most. An account without a username is not found "
                    + "this way; a review names its player by id.")
    List<PlayerResponse> find(
            @Parameter(description = "How the username starts: 1 to 20 letters, digits or underscores.") @RequestParam
                    String username) {
        return profile.players(username);
    }

    @GetMapping("/{userId}")
    @Operation(operationId = "getPlayer", summary = "One account, as a reviewer sees it")
    PlayerResponse get(@PathVariable UUID userId) {
        return profile.player(userId);
    }

    @PutMapping("/{userId}/roles")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "setUserRoles",
            summary = "Replace a user's roles",
            description = "Takes effect when that user's access token is next renewed, within minutes.")
    void setRoles(
            @AuthenticationPrincipal CurrentUser admin,
            @PathVariable UUID userId,
            @Valid @RequestBody SetRolesRequest request) {
        profile.setRoles(admin, userId, request.roles());
    }
}

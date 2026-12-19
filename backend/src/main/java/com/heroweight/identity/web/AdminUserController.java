package com.heroweight.identity.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.identity.web.AuthDtos.DeleteAccountRequest;
import com.heroweight.identity.web.AuthDtos.PlayerResponse;
import com.heroweight.identity.web.AuthDtos.SetRolesRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    @DeleteMapping("/{userId}/picture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "takeDownPicture",
            summary = "Take somebody's profile picture down",
            description = "For a picture that breaks the terms. The player is told, and is shown by an avatar again. "
                    + "Fine when there was no picture.")
    void takeDownPicture(@PathVariable UUID userId) {
        profile.takeDownPicture(userId);
    }

    @PostMapping("/{userId}/deletion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteUserAccount",
            summary = "Start the deletion of somebody's account",
            description = "For a person who asked by email: signed out everywhere at once, told the date by "
                    + "email, erased after the grace period unless they sign in before then. With "
                    + "`immediately`, erased at the next nightly run: for an account that should not exist.")
    void delete(
            @AuthenticationPrincipal CurrentUser admin,
            @PathVariable UUID userId,
            @RequestBody(required = false) DeleteAccountRequest request) {
        profile.deleteAccount(admin, userId, request != null && Boolean.TRUE.equals(request.immediately()));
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

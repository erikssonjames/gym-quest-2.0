package com.gymquest.identity.web;

import com.gymquest.identity.CurrentUser;
import com.gymquest.identity.web.AuthDtos.SetRolesRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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

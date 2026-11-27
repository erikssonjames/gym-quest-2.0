package com.gymquest.identity.web;

import com.gymquest.identity.CurrentUser;
import com.gymquest.identity.web.AuthDtos.ChangePasswordRequest;
import com.gymquest.identity.web.AuthDtos.ConfirmEmailRequest;
import com.gymquest.identity.web.AuthDtos.MeResponse;
import com.gymquest.identity.web.AuthDtos.SessionResponse;
import com.gymquest.identity.web.AuthDtos.UpdateProfileRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own account. */
@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "me")
@SecurityRequirement(name = "accessToken")
class MeController {

    private final ProfileService profile;

    MeController(ProfileService profile) {
        this.profile = profile;
    }

    @GetMapping
    @Operation(operationId = "getMe", summary = "The signed-in user's account")
    MeResponse me(@AuthenticationPrincipal CurrentUser caller) {
        return profile.me(caller);
    }

    @PatchMapping
    @Operation(operationId = "updateMe", summary = "Change username or display name")
    MeResponse update(@AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody UpdateProfileRequest request) {
        return profile.updateProfile(caller, request.username(), request.displayName());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteMe",
            summary = "Delete the account",
            description = "Signs out every device at once. The account is erased after the grace period, "
                    + "unless the user signs in again before then.")
    void delete(@AuthenticationPrincipal CurrentUser caller) {
        profile.requestDeletion(caller);
    }

    @PostMapping("/email-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(operationId = "sendEmailVerification", summary = "Email a new code for confirming the address")
    void sendEmailVerification(@AuthenticationPrincipal CurrentUser caller) {
        profile.sendEmailVerification(caller);
    }

    @PostMapping("/email-verification/confirm")
    @Operation(operationId = "confirmEmail", summary = "Confirm the email address with the emailed code")
    MeResponse confirmEmail(
            @AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody ConfirmEmailRequest request) {
        return profile.confirmEmail(caller, request.code());
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "changePassword",
            summary = "Change the password, or set one on an account that has none",
            description = "Signs out every other device.")
    void changePassword(
            @AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody ChangePasswordRequest request) {
        profile.changePassword(caller, request.currentPassword(), request.newPassword());
    }

    @GetMapping("/sessions")
    @Operation(operationId = "listSessions", summary = "The devices the user is signed in on")
    List<SessionResponse> sessions(@AuthenticationPrincipal CurrentUser caller) {
        return profile.sessions(caller);
    }

    @DeleteMapping("/sessions/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "revokeSession", summary = "Sign one device out")
    void revokeSession(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID sessionId) {
        profile.revokeSession(caller, sessionId);
    }
}

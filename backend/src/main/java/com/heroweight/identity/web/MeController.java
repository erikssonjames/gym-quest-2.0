package com.heroweight.identity.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.identity.account.PictureScaler;
import com.heroweight.identity.web.AuthDtos.BodyweightRequest;
import com.heroweight.identity.web.AuthDtos.ChangePasswordRequest;
import com.heroweight.identity.web.AuthDtos.ConsentRequest;
import com.heroweight.identity.web.AuthDtos.MeResponse;
import com.heroweight.identity.web.AuthDtos.SessionResponse;
import com.heroweight.identity.web.AuthDtos.UpdateProfileRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
    @Operation(operationId = "updateMe", summary = "Change username, display name, time zone or avatar")
    MeResponse update(@AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody UpdateProfileRequest request) {
        return profile.updateProfile(
                caller, request.username(), request.displayName(), request.timeZone(), request.avatar(), request.cardStyle());
    }

    @PutMapping(
            path = "/picture",
            consumes = {MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_PNG_VALUE})
    @Operation(
            operationId = "setPicture",
            summary = "Be shown by a picture of your own",
            description = "The body is the picture itself, a JPEG or a PNG of 10 MB at most. A square is taken from "
                    + "its middle and kept small, without anything else the file held, such as where it was taken. "
                    + "Everybody can see it. `picture_unreadable`, `picture_too_large`.",
            requestBody =
                    @io.swagger.v3.oas.annotations.parameters.RequestBody(
                            required = true,
                            content =
                                    @Content(
                                            mediaType = MediaType.IMAGE_JPEG_VALUE,
                                            schema = @Schema(type = "string", format = "binary"))))
    MeResponse setPicture(@AuthenticationPrincipal CurrentUser caller, HttpServletRequest request) throws IOException {
        // Read by hand to stop at the limit, whatever length the request says it has.
        byte[] upload = request.getInputStream().readNBytes(PictureScaler.MAX_BYTES + 1);
        // Scaled before the transaction begins, so that no database connection waits for it.
        return profile.setPicture(caller, PictureScaler.scale(upload));
    }

    @DeleteMapping("/picture")
    @Operation(
            operationId = "removePicture",
            summary = "Take your picture down",
            description = "You are shown by your avatar again. Fine when there was no picture.")
    MeResponse removePicture(@AuthenticationPrincipal CurrentUser caller) {
        return profile.removePicture(caller);
    }

    @PostMapping("/consent")
    @Operation(
            operationId = "giveConsent",
            summary = "Say how old you are, once, and agree to the terms in force",
            description = "For an account that has not done both: one from before they were asked, and every "
                    + "account when the terms have changed. Somebody too young is refused with `too_young`; "
                    + "terms that are not the ones in force with `terms_changed`.")
    MeResponse consent(@AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody ConsentRequest request) {
        return profile.consent(caller, request.birthDate(), request.termsVersion());
    }

    @PutMapping("/bodyweight")
    @Operation(
            operationId = "setBodyweight",
            summary = "Tell HeroWeight what you weigh",
            description = "Optional. The first time the player has to agree to it being kept (`consent`), "
                    + "or the answer is `consent_required`. Nobody else is shown the number.")
    MeResponse setBodyweight(
            @AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody BodyweightRequest request) {
        return profile.setBodyweight(caller, request.kg(), Boolean.TRUE.equals(request.consent()));
    }

    @DeleteMapping("/bodyweight")
    @Operation(
            operationId = "removeBodyweight",
            summary = "Take the weight back",
            description = "Withdraws the agreement. The number is erased at once.")
    MeResponse removeBodyweight(@AuthenticationPrincipal CurrentUser caller) {
        return profile.removeBodyweight(caller);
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

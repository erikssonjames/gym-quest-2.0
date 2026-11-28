package com.gymquest.identity.web;

import com.gymquest.identity.Role;
import com.gymquest.identity.account.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The request and response bodies of the identity endpoints. */
final class AuthDtos {

    private AuthDtos() {}

    static final String PASSWORD_MESSAGE = "must be at least 8 characters";
    static final String CODE_MESSAGE = "must be the 6 digits from the email";

    @Schema(name = "SignUpRequest")
    record SignUpRequest(@NotBlank @Email @Size(max = 254) String email) {}

    @Schema(name = "ConfirmSignUpRequest")
    record ConfirmSignUpRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "\\d{6}", message = CODE_MESSAGE) String code,
            @NotNull @Size(min = 8, max = 72, message = PASSWORD_MESSAGE) String password,
            @Schema(description = "What the user will see in their list of signed-in devices, e.g. \"Pixel 9\".")
                    @Size(max = 60)
                    String deviceName) {}

    @Schema(name = "LoginRequest")
    record LoginRequest(
            @NotBlank @Size(max = 254) String email,
            @NotBlank @Size(max = 200) String password,
            @Size(max = 60) String deviceName) {}

    @Schema(name = "SocialSignInRequest")
    record SocialSignInRequest(
            @Schema(description = "The ID token the app received from Google or Apple.") @NotBlank String idToken,
            @Schema(description = "The nonce the app gave the provider, if it used one.") @Size(max = 200)
                    String nonce,
            @Schema(description = "Apple only shares the name with the app, and only on the first sign-in.")
                    @Size(max = 40)
                    String displayName,
            @Size(max = 60) String deviceName) {}

    @Schema(name = "RefreshRequest")
    record RefreshRequest(@NotBlank String refreshToken) {}

    @Schema(name = "LogoutRequest")
    record LogoutRequest(@NotBlank String refreshToken) {}

    @Schema(name = "PasswordResetRequest")
    record PasswordResetRequest(@NotBlank @Email @Size(max = 254) String email) {}

    @Schema(name = "PasswordResetConfirmRequest")
    record PasswordResetConfirmRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "\\d{6}", message = CODE_MESSAGE) String code,
            @NotNull @Size(min = 8, max = 72, message = PASSWORD_MESSAGE) String newPassword) {}

    @Schema(name = "AuthResponse")
    record AuthResponse(
            @Schema(description = "Sent as a bearer token on every request.") @NotNull String accessToken,
            @NotNull Instant accessTokenExpiresAt,
            @Schema(description = "Exchanged for the next pair of tokens. Each one works once.") @NotNull
                    String refreshToken,
            @NotNull MeResponse user,
            @Schema(
                            description = "True when this sign-in cancelled a pending account deletion.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean accountRestored) {}

    @Schema(name = "Me")
    record MeResponse(
            @NotNull UUID id,
            @Schema(description = "Always an address the user has proven is theirs. Missing when there is none.")
                    String email,
            @Schema(description = "Missing until the user has picked one.") String username,
            String displayName,
            @NotNull List<Role> roles,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean hasPassword,
            @NotNull List<SocialProvider> providers,
            @Schema(
                            description = "The account is banned. Only the account's own endpoints and its sanctions "
                                    + "answer; everything else is refused with `account_banned`.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean banned,
            @Schema(
                            description = "The time zone the user's days are counted in, as an IANA name such as "
                                    + "`Europe/Stockholm`. Missing until a phone has named one; UTC until then.")
                    String timeZone,
            @NotNull Instant createdAt) {}

    @Schema(name = "Player", description = "An account as a reviewer sees it. It never carries an email address.")
    record PlayerResponse(
            @NotNull UUID id,
            @Schema(description = "Missing until the user has picked one.") String username,
            String displayName,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean banned,
            @NotNull Instant createdAt) {}

    @Schema(name = "UpdateProfileRequest", description = "Fields left out stay as they are.")
    record UpdateProfileRequest(
            @Pattern(regexp = "[A-Za-z0-9_]{3,20}", message = "must be 3 to 20 letters, digits or underscores")
                    String username,
            @Size(min = 1, max = 40) String displayName,
            @Schema(
                            description = "The time zone of the phone, as an IANA name such as `Europe/Stockholm`. "
                                    + "The app sends it when it differs from the one on the account.")
                    @Size(min = 1, max = 64)
                    String timeZone) {}

    @Schema(name = "ChangePasswordRequest")
    record ChangePasswordRequest(
            @Schema(description = "Required when the account already has a password.") @Size(max = 200)
                    String currentPassword,
            @NotNull @Size(min = 8, max = 72, message = PASSWORD_MESSAGE) String newPassword) {}

    @Schema(name = "Session")
    record SessionResponse(
            @NotNull UUID id,
            String deviceName,
            String platform,
            String appVersion,
            @NotNull Instant createdAt,
            @NotNull Instant lastSeenAt,
            @Schema(description = "True for the device making this request.", requiredMode = RequiredMode.REQUIRED)
                    boolean current) {}

    @Schema(name = "SetRolesRequest")
    record SetRolesRequest(@NotNull Set<Role> roles) {}
}

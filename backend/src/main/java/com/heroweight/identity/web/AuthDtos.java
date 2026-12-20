package com.heroweight.identity.web;

import com.heroweight.identity.Face;
import com.heroweight.identity.Role;
import com.heroweight.identity.account.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The request and response bodies of the identity endpoints. */
final class AuthDtos {

    private AuthDtos() {}

    static final String PASSWORD_MESSAGE = "must be at least 8 characters";
    static final String CODE_MESSAGE = "must be the 6 digits from the email";

    @Schema(name = "SignUpRequest")
    record SignUpRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @Schema(
                            description = "The person's date of birth. Somebody too young is refused with "
                                    + "`too_young` before a code is sent. It is not kept.")
                    @NotNull
                    @Past
                    LocalDate birthDate) {}

    @Schema(name = "ConfirmSignUpRequest")
    record ConfirmSignUpRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "\\d{6}", message = CODE_MESSAGE) String code,
            @NotNull @Size(min = 8, max = 72, message = PASSWORD_MESSAGE) String password,
            @Schema(description = "The person's date of birth, as in the first step. It is not kept.")
                    @NotNull
                    @Past
                    LocalDate birthDate,
            @Schema(
                            description = "The version of the terms the person agreed to, as `/api/v1/meta` "
                                    + "named it. Any other than the one in force is refused with `terms_changed`.")
                    @NotBlank
                    @Size(max = 20)
                    String termsVersion,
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
            @Schema(
                            description = "Needed when this sign-in creates the account, together with "
                                    + "`termsVersion`: without them a new person is refused with "
                                    + "`sign_up_details_required`. Not kept.")
                    @Past
                    LocalDate birthDate,
            @Schema(description = "The version of the terms the person agreed to. Needed when the account is new.")
                    @Size(max = 20)
                    String termsVersion,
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
            @Schema(description = "What other players see next to the name.") @NotNull Face face,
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
            @Schema(
                            description = "The person has said how old they are and was old enough. False only "
                                    + "for an account from before that was asked: the app asks before anything else.",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean ageConfirmed,
            @Schema(
                            description = "The account has agreed to the terms in force. When false the app asks "
                                    + "before anything else (`POST /api/v1/me/consent`).",
                            requiredMode = RequiredMode.REQUIRED)
                    boolean termsAccepted,
            @Schema(
                            description = "What the player weighs, in kilograms. Missing unless they chose to "
                                    + "tell. Nobody else is shown it.")
                    BigDecimal bodyweightKg,
            @NotNull Instant createdAt) {}

    @Schema(name = "ConsentRequest")
    record ConsentRequest(
            @Schema(description = "Needed while `ageConfirmed` is false. It is checked and not kept.") @Past
                    LocalDate birthDate,
            @Schema(description = "The version of the terms the person agreed to, as `/api/v1/meta` named it.")
                    @NotBlank
                    @Size(max = 20)
                    String termsVersion) {}

    @Schema(name = "BodyweightRequest")
    record BodyweightRequest(
            @NotNull
                    @DecimalMin("30.0")
                    @DecimalMax("300.0")
                    @Digits(integer = 3, fraction = 1, message = "must have one decimal at most")
                    BigDecimal kg,
            @Schema(
                            description = "The player agrees to their weight being kept. Has to be true the first "
                                    + "time; a later change of the number needs no second agreement.")
                    Boolean consent) {}

    @Schema(name = "DeleteAccountRequest")
    record DeleteAccountRequest(
            @Schema(
                            description = "Erase at the next nightly run, without the grace period. For an "
                                    + "account that should not exist, such as one of a child.")
                    Boolean immediately) {}

    @Schema(name = "Player", description = "An account as a reviewer sees it. It never carries an email address.")
    record PlayerResponse(
            @NotNull UUID id,
            @Schema(description = "Missing until the user has picked one.") String username,
            String displayName,
            @NotNull Face face,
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
                    String timeZone,
            @Schema(
                            description = "One of the avatars the app draws, by its name. Choosing one takes the "
                                    + "player's picture down. One whose name starts with `supporter-` comes "
                                    + "with HeroWeight Plus, and is `membership_required` (402) without it.")
                    @Pattern(regexp = "[a-z0-9-]{1,30}", message = "must be the name of an avatar")
                    String avatar) {}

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

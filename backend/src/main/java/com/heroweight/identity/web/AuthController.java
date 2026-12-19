package com.heroweight.identity.web;

import com.heroweight.identity.account.SocialProvider;
import com.heroweight.identity.web.AuthDtos.AuthResponse;
import com.heroweight.identity.web.AuthDtos.LoginRequest;
import com.heroweight.identity.web.AuthDtos.LogoutRequest;
import com.heroweight.identity.web.AuthDtos.PasswordResetConfirmRequest;
import com.heroweight.identity.web.AuthDtos.PasswordResetRequest;
import com.heroweight.identity.web.AuthDtos.RefreshRequest;
import com.heroweight.identity.web.AuthDtos.ConfirmSignUpRequest;
import com.heroweight.identity.web.AuthDtos.SignUpRequest;
import com.heroweight.identity.web.AuthDtos.SocialSignInRequest;
import com.heroweight.platform.ApiException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The endpoints that need no access token: getting one, renewing it, and recovering an account. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "auth")
class AuthController {

    private final AuthService auth;

    AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/sign-up")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            operationId = "requestSignUp",
            summary = "Start creating an account: email a code to the address",
            description = "No account exists until the code is sent back to /sign-up/confirm. Somebody "
                    + "younger than the minimum age is refused with `too_young`.")
    void requestSignUp(@Valid @RequestBody SignUpRequest request) {
        auth.startSignUp(request.email(), request.birthDate());
    }

    @PostMapping("/sign-up/confirm")
    @Operation(
            operationId = "confirmSignUp",
            summary = "Create the account with the emailed code and a password, and sign in",
            description = "Safe to retry: once the account exists, the same email and password sign in to it.")
    AuthResponse confirmSignUp(@Valid @RequestBody ConfirmSignUpRequest request) {
        try {
            return auth.completeSignUp(
                    request.email(),
                    request.code(),
                    request.password(),
                    request.birthDate(),
                    request.termsVersion(),
                    request.deviceName());
        } catch (ApiException taken) {
            if (!taken.code().equals("email_taken")) {
                throw taken;
            }
            // Most likely a retry of a sign-up whose reply was lost. If the password fits, it is the same person.
            try {
                return auth.login(request.email(), request.password(), request.deviceName());
            } catch (ApiException wrongPassword) {
                throw wrongPassword.code().equals("invalid_credentials") ? taken : wrongPassword;
            }
        }
    }

    @PostMapping("/login")
    @Operation(operationId = "login", summary = "Sign in with email and password")
    AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return auth.login(request.email(), request.password(), request.deviceName());
    }

    @PostMapping("/google")
    @Operation(operationId = "signInWithGoogle", summary = "Sign in, or sign up, with a Google ID token")
    AuthResponse google(@Valid @RequestBody SocialSignInRequest request) {
        return social(SocialProvider.GOOGLE, request);
    }

    @PostMapping("/apple")
    @Operation(operationId = "signInWithApple", summary = "Sign in, or sign up, with an Apple identity token")
    AuthResponse apple(@Valid @RequestBody SocialSignInRequest request) {
        return social(SocialProvider.APPLE, request);
    }

    @PostMapping("/refresh")
    @Operation(
            operationId = "refreshTokens",
            summary = "Exchange a refresh token for a new access token and the next refresh token")
    AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return auth.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "logout", summary = "Sign this device out")
    void logout(@Valid @RequestBody LogoutRequest request) {
        auth.logout(request.refreshToken());
    }

    @PostMapping("/password-reset")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            operationId = "requestPasswordReset",
            summary = "Email a password-reset code",
            description = "Answers the same whether or not the address has an account.")
    void requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        auth.requestPasswordReset(request.email());
    }

    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "confirmPasswordReset",
            summary = "Set a new password with the emailed code",
            description = "Signs the account out on every device.")
    void confirmPasswordReset(@Valid @RequestBody PasswordResetConfirmRequest request) {
        auth.confirmPasswordReset(request.email(), request.code(), request.newPassword());
    }

    private AuthResponse social(SocialProvider provider, SocialSignInRequest request) {
        return auth.socialSignIn(
                provider,
                request.idToken(),
                request.nonce(),
                request.displayName(),
                request.birthDate(),
                request.termsVersion(),
                request.deviceName());
    }
}

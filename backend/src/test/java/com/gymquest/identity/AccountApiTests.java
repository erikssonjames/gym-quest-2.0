package com.gymquest.identity;

import static com.gymquest.support.TestApi.PASSWORD;
import static com.gymquest.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.gymquest.ApiIntegrationTest;
import com.gymquest.identity.account.AccountPurger;
import com.gymquest.support.RecordingMailer;
import com.gymquest.support.TestApi;
import com.gymquest.support.TestApi.Reply;
import com.gymquest.support.TestApi.SignedIn;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/** Signing up, signing in with a password, the profile, passwords and account deletion. */
@ApiIntegrationTest
class AccountApiTests {

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AccountPurger purger;

    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(port);
    }

    @Test
    void signingUpSignsInAndTheEmailedCodeVerifiesTheAddress() {
        String email = newEmail();

        SignedIn signedIn = api.register(email);

        JsonNode user = signedIn.body().get("user");
        assertThat(user.get("email").asString()).isEqualTo(email);
        assertThat(user.get("emailVerified").asBoolean()).isFalse();
        assertThat(user.get("hasPassword").asBoolean()).isTrue();
        assertThat(user.get("roles")).isEmpty();
        assertThat(user.has("username")).isFalse();
        assertThat(signedIn.body().get("accountRestored").asBoolean()).isFalse();

        Reply me = api.get("/api/v1/me", signedIn.accessToken());
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.text("id")).isEqualTo(signedIn.userId());

        String code = mailer.awaitCode(email, "Confirm your email");
        String wrongCode = code.equals("000000") ? "111111" : "000000";
        Reply wrong = api.post("/api/v1/me/email-verification/confirm", Map.of("code", wrongCode), signedIn.accessToken());
        assertThat(wrong.status()).isEqualTo(400);
        assertThat(wrong.code()).isEqualTo("invalid_code");

        Reply confirmed = api.post("/api/v1/me/email-verification/confirm", Map.of("code", code), signedIn.accessToken());
        assertThat(confirmed.status()).isEqualTo(200);
        assertThat(confirmed.body().get("emailVerified").asBoolean()).isTrue();
    }

    @Test
    void emailsDifferingOnlyInCaseAreTheSameAccount() {
        String email = newEmail();
        SignedIn first = api.register(email);

        SignedIn second = api.login(email.toUpperCase(), PASSWORD);

        assertThat(second.userId()).isEqualTo(first.userId());
    }

    @Test
    void signingUpAgainWithTheSamePasswordSignsInAndAnotherPasswordIsRefused() {
        String email = newEmail();
        SignedIn first = api.register(email);

        SignedIn retry = api.register(email);
        assertThat(retry.userId()).isEqualTo(first.userId());

        Reply taken = api.post("/api/v1/auth/register", Map.of("email", email, "password", "another password"), null);
        assertThat(taken.status()).isEqualTo(409);
        assertThat(taken.code()).isEqualTo("email_taken");
    }

    @Test
    void invalidSignUpFieldsAreListedByName() {
        Reply reply = api.post("/api/v1/auth/register", Map.of("email", "not-an-email", "password", "short"), null);

        assertThat(reply.status()).isEqualTo(400);
        assertThat(reply.code()).isEqualTo("validation_failed");
        assertThat(reply.body().get("requestId").asString()).isNotBlank();
        assertThat(reply.body().get("errors"))
                .extracting(error -> error.get("field").asString())
                .containsExactlyInAnyOrder("email", "password");
    }

    @Test
    void aWrongPasswordIsRefusedAndSeveralInARowLockSignIn() {
        String email = newEmail();
        api.register(email);

        // The test profile locks after three wrong passwords.
        for (int attempt = 0; attempt < 3; attempt++) {
            Reply wrong = api.post("/api/v1/auth/login", Map.of("email", email, "password", "wrong password"), null);
            assertThat(wrong.status()).isEqualTo(401);
            assertThat(wrong.code()).isEqualTo("invalid_credentials");
            assertThat(wrong.body().get("requestId").asString()).isNotBlank();
        }

        Reply locked = api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD), null);
        assertThat(locked.status()).isEqualTo(429);
        assertThat(locked.code()).isEqualTo("account_locked");
    }

    @Test
    void anUnknownEmailGetsTheSameAnswerAsAWrongPassword() {
        Reply reply = api.post("/api/v1/auth/login", Map.of("email", newEmail(), "password", PASSWORD), null);

        assertThat(reply.status()).isEqualTo(401);
        assertThat(reply.code()).isEqualTo("invalid_credentials");
    }

    @Test
    void aUsernameIsStoredInLowerCaseAndMustBeFreeAndWellFormed() {
        SignedIn first = api.register(newEmail());
        SignedIn second = api.register(newEmail());
        String username = "Lifter_" + first.userId().substring(24);

        Reply updated = api.patch(
                "/api/v1/me", Map.of("username", username, "displayName", "  Sam   Lifter "), first.accessToken());
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.text("username")).isEqualTo(username.toLowerCase());
        assertThat(updated.text("displayName")).isEqualTo("Sam Lifter");

        Reply taken = api.patch("/api/v1/me", Map.of("username", username.toUpperCase()), second.accessToken());
        assertThat(taken.status()).isEqualTo(409);
        assertThat(taken.code()).isEqualTo("username_taken");

        Reply reserved = api.patch("/api/v1/me", Map.of("username", "Admin"), second.accessToken());
        assertThat(reserved.status()).isEqualTo(409);

        Reply malformed = api.patch("/api/v1/me", Map.of("username", "no spaces"), second.accessToken());
        assertThat(malformed.status()).isEqualTo(400);
        assertThat(malformed.body().get("errors").get(0).get("field").asString()).isEqualTo("username");

        // Sending only the display name leaves the username alone.
        Reply renamed = api.patch("/api/v1/me", Map.of("displayName", "Sam"), first.accessToken());
        assertThat(renamed.text("username")).isEqualTo(username.toLowerCase());
        assertThat(renamed.text("displayName")).isEqualTo("Sam");
    }

    @Test
    void aForgottenPasswordIsResetWithAnEmailedCodeAndEveryDeviceIsSignedOut() {
        String email = newEmail();
        SignedIn before = api.register(email);

        assertThat(api.post("/api/v1/auth/password-reset", Map.of("email", email), null).status())
                .isEqualTo(202);
        // An address without an account gets the same answer.
        assertThat(api.post("/api/v1/auth/password-reset", Map.of("email", newEmail()), null).status())
                .isEqualTo(202);

        String code = mailer.awaitCode(email, "Reset your");
        String wrongCode = code.equals("000000") ? "111111" : "000000";
        Reply wrong = api.post(
                "/api/v1/auth/password-reset/confirm",
                Map.of("email", email, "code", wrongCode, "newPassword", "a brand new password"),
                null);
        assertThat(wrong.status()).isEqualTo(400);
        assertThat(wrong.code()).isEqualTo("invalid_code");

        Reply reset = api.post(
                "/api/v1/auth/password-reset/confirm",
                Map.of("email", email, "code", code, "newPassword", "a brand new password"),
                null);
        assertThat(reset.status()).isEqualTo(204);

        assertThat(api.refresh(before.refreshToken()).status()).isEqualTo(401);
        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD), null).status())
                .isEqualTo(401);
        SignedIn after = api.login(email, "a brand new password");
        // Receiving the code proved the address.
        assertThat(after.body().get("user").get("emailVerified").asBoolean()).isTrue();
    }

    @Test
    void aSecondCodeCannotBeRequestedStraightAway() {
        SignedIn signedIn = api.register(newEmail());

        Reply again = api.post("/api/v1/me/email-verification", null, signedIn.accessToken());

        assertThat(again.status()).isEqualTo(429);
        assertThat(again.code()).isEqualTo("code_sent_recently");
    }

    @Test
    void aCodeStopsWorkingAfterTooManyWrongGuesses() {
        String email = newEmail();
        SignedIn signedIn = api.register(email);
        String code = mailer.awaitCode(email, "Confirm your email");
        String wrongCode = code.equals("000000") ? "111111" : "000000";

        for (int attempt = 0; attempt < 5; attempt++) {
            api.post("/api/v1/me/email-verification/confirm", Map.of("code", wrongCode), signedIn.accessToken());
        }

        Reply tooLate = api.post("/api/v1/me/email-verification/confirm", Map.of("code", code), signedIn.accessToken());
        assertThat(tooLate.status()).isEqualTo(400);
        assertThat(tooLate.code()).isEqualTo("invalid_code");
    }

    @Test
    void changingThePasswordNeedsTheCurrentOneAndSignsOutOtherDevices() {
        String email = newEmail();
        SignedIn phone = api.register(email);
        SignedIn tablet = api.login(email, PASSWORD);

        Reply wrong = api.put(
                "/api/v1/me/password",
                Map.of("currentPassword", "not my password", "newPassword", "a brand new password"),
                phone.accessToken());
        assertThat(wrong.status()).isEqualTo(400);
        assertThat(wrong.code()).isEqualTo("wrong_password");

        Reply changed = api.put(
                "/api/v1/me/password",
                Map.of("currentPassword", PASSWORD, "newPassword", "a brand new password"),
                phone.accessToken());
        assertThat(changed.status()).isEqualTo(204);

        assertThat(api.refresh(tablet.refreshToken()).status()).isEqualTo(401);
        assertThat(api.refresh(phone.refreshToken()).status()).isEqualTo(200);
        api.login(email, "a brand new password");
    }

    @Test
    void deletingAnAccountSignsOutEverywhereAndSigningInAgainRestoresIt() {
        String email = newEmail();
        SignedIn signedIn = api.register(email);

        assertThat(api.delete("/api/v1/me", signedIn.accessToken()).status()).isEqualTo(204);

        // The access token has not expired, but the account behind it is on its way out.
        assertThat(api.get("/api/v1/me", signedIn.accessToken()).status()).isEqualTo(401);
        assertThat(api.refresh(signedIn.refreshToken()).status()).isEqualTo(401);
        assertThat(mailer.await(email, "will be deleted").text()).contains("sign in before then");

        SignedIn back = api.login(email, PASSWORD);
        assertThat(back.body().get("accountRestored").asBoolean()).isTrue();
        assertThat(api.get("/api/v1/me", back.accessToken()).status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select purge_after from app_user where email = ?", Object.class, email))
                .isNull();
    }

    @Test
    void anAccountIsErasedOnceItsGracePeriodIsOver() {
        String email = newEmail();
        SignedIn signedIn = api.register(email);
        api.delete("/api/v1/me", signedIn.accessToken());

        // Not due yet: thirty days of grace remain.
        purger.purgeDue();
        assertThat(count("app_user where email = ?", email)).isEqualTo(1);

        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where email = ?", email);
        assertThat(purger.purgeDue()).isEqualTo(1);

        assertThat(count("app_user where email = ?", email)).isZero();
        assertThat(count("auth_session where user_id = ?::uuid", signedIn.userId())).isZero();
        assertThat(count("email_code where user_id = ?::uuid", signedIn.userId())).isZero();
        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD), null).status())
                .isEqualTo(401);
    }

    private int count(String fromWhere, String argument) {
        return jdbc.queryForObject("select count(*) from " + fromWhere, Integer.class, argument);
    }
}

package com.gymquest.identity;

import static com.gymquest.support.TestApi.PASSWORD;
import static com.gymquest.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.gymquest.ApiIntegrationTest;
import com.gymquest.support.RecordingMailer;
import com.gymquest.support.TestApi;
import com.gymquest.support.TestApi.Reply;
import com.gymquest.support.TestApi.SignedIn;
import com.gymquest.support.TestIdentityProvider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

/** Signing in with Google and Apple ID tokens, issued here by a local stand-in for both. */
@ApiIntegrationTest
class SocialSignInApiTests {

    @Value("${local.server.port}")
    int port;

    @Autowired
    TestIdentityProvider provider;

    @Autowired
    RecordingMailer mailer;

    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(port);
    }

    @Test
    void aFirstGoogleSignInCreatesAnAccountAndLaterOnesFindIt() {
        String subject = newSubject();
        String email = newEmail();
        Map<String, Object> claims = Map.of("email", email, "email_verified", true, "name", "Sam Lifter");

        Reply first = google(provider.googleToken(subject, claims));

        assertThat(first.status()).isEqualTo(200);
        JsonNode user = first.body().get("user");
        assertThat(user.get("email").asString()).isEqualTo(email);
        assertThat(user.get("emailVerified").asBoolean()).isTrue();
        assertThat(user.get("hasPassword").asBoolean()).isFalse();
        assertThat(user.get("displayName").asString()).isEqualTo("Sam Lifter");
        assertThat(user.get("providers")).extracting(JsonNode::asString).containsExactly("GOOGLE");
        assertThat(api.get("/api/v1/me", first.text("accessToken")).status()).isEqualTo(200);

        // Google may report a new address later; the account is found by Google's id for the person.
        Reply again = google(provider.googleToken(subject, Map.of("email", newEmail(), "email_verified", true)));
        assertThat(again.body().get("user").get("id").asString())
                .isEqualTo(user.get("id").asString());
        assertThat(again.body().get("user").get("email").asString()).isEqualTo(email);
    }

    @Test
    void googleSignInJoinsAnAccountWhoseEmailIsAlreadyVerified() {
        String email = newEmail();
        SignedIn withPassword = api.register(email);
        api.post(
                "/api/v1/me/email-verification/confirm",
                Map.of("code", mailer.awaitCode(email, "Confirm your email")),
                withPassword.accessToken());

        Reply joined = google(provider.googleToken(newSubject(), Map.of("email", email, "email_verified", true)));

        assertThat(joined.status()).isEqualTo(200);
        assertThat(joined.body().get("user").get("id").asString()).isEqualTo(withPassword.userId());
        assertThat(joined.body().get("user").get("hasPassword").asBoolean()).isTrue();
        // Both ways of signing in keep working.
        api.login(email, PASSWORD);
        assertThat(api.refresh(withPassword.refreshToken()).status()).isEqualTo(200);
    }

    @Test
    void googleSignInTakesOverAnUnverifiedAccountAndRemovesItsPassword() {
        // Someone signs up with an address they do not own, hoping its owner joins later.
        String email = newEmail();
        SignedIn squatter = api.register(email);

        Reply owner = google(provider.googleToken(newSubject(), Map.of("email", email, "email_verified", true)));

        assertThat(owner.status()).isEqualTo(200);
        assertThat(owner.body().get("user").get("hasPassword").asBoolean()).isFalse();
        assertThat(owner.body().get("user").get("emailVerified").asBoolean()).isTrue();
        assertThat(api.refresh(squatter.refreshToken()).status()).isEqualTo(401);
        assertThat(api.post("/api/v1/auth/login", Map.of("email", email, "password", PASSWORD), null).status())
                .isEqualTo(401);
    }

    @Test
    void anAddressTheProviderHasNotVerifiedDoesNotOpenAnExistingAccount() {
        String email = newEmail();
        api.register(email);

        Reply reply = google(provider.googleToken(newSubject(), Map.of("email", email, "email_verified", false)));

        assertThat(reply.status()).isEqualTo(409);
        assertThat(reply.code()).isEqualTo("email_taken");
    }

    @Test
    void tokensForAnotherAppForgedOrExpiredAreRefused() {
        Map<String, Object> claims = Map.of("email", newEmail(), "email_verified", true);

        for (String token : new String[] {
            provider.googleTokenForAnotherApp(newSubject(), claims),
            provider.forgedGoogleToken(newSubject(), claims),
            provider.expiredGoogleToken(newSubject(), claims),
            // A real Apple token is not a Google token.
            provider.appleToken(newSubject(), claims),
            "not-a-token",
        }) {
            Reply reply = google(token);
            assertThat(reply.status()).isEqualTo(401);
            assertThat(reply.code()).isEqualTo("invalid_id_token");
        }
    }

    @Test
    void appleSignInChecksTheNonceAndTakesTheNameFromTheApp() throws Exception {
        String subject = newSubject();
        String email = newEmail();
        String nonce = UUID.randomUUID().toString();
        // Apple puts the SHA-256 of the nonce in the token, and has sent email_verified as a string.
        String hashedNonce = HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256").digest(nonce.getBytes(StandardCharsets.UTF_8)));
        String token = provider.appleToken(
                subject, Map.of("email", email, "email_verified", "true", "nonce", hashedNonce));

        Reply wrongNonce = api.post("/api/v1/auth/apple", Map.of("idToken", token, "nonce", "another nonce"), null);
        assertThat(wrongNonce.status()).isEqualTo(401);
        assertThat(wrongNonce.code()).isEqualTo("invalid_id_token");

        Reply signedIn = api.post(
                "/api/v1/auth/apple", Map.of("idToken", token, "nonce", nonce, "displayName", "Alex Appleseed"), null);
        assertThat(signedIn.status()).isEqualTo(200);
        JsonNode user = signedIn.body().get("user");
        assertThat(user.get("emailVerified").asBoolean()).isTrue();
        assertThat(user.get("displayName").asString()).isEqualTo("Alex Appleseed");
        assertThat(user.get("providers")).extracting(JsonNode::asString).containsExactly("APPLE");
    }

    @Test
    void aSocialAccountCanSetAPasswordWithoutHavingOne() {
        String email = newEmail();
        Reply signedIn = google(provider.googleToken(newSubject(), Map.of("email", email, "email_verified", true)));

        Reply set = api.put(
                "/api/v1/me/password", Map.of("newPassword", "a brand new password"), signedIn.text("accessToken"));

        assertThat(set.status()).isEqualTo(204);
        api.login(email, "a brand new password");
    }

    private Reply google(String idToken) {
        return api.post("/api/v1/auth/google", Map.of("idToken", idToken), null);
    }

    private static String newSubject() {
        return UUID.randomUUID().toString();
    }
}

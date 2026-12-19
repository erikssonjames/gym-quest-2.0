package com.heroweight.identity;

import static com.heroweight.support.TestApi.PASSWORD;
import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.session.SessionService;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/** Access tokens, refresh-token rotation, signing out, and the list of signed-in devices. */
@ApiIntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class SessionApiTests {

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SessionService sessions;

    @Autowired
    RecordingMailer mailer;

    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
    }

    @Test
    void aRequestWithoutAValidTokenGetsAProblemDocument() {
        Reply missing = api.get("/api/v1/me", null, "X-Request-Id", "it-no-token");
        assertThat(missing.status()).isEqualTo(401);
        assertThat(missing.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/problem+json");
        assertThat(missing.code()).isEqualTo("unauthenticated");
        assertThat(missing.text("requestId")).isEqualTo("it-no-token");

        Reply garbage = api.get("/api/v1/me", "not-a-token", "X-Request-Id", "it-bad-token");
        assertThat(garbage.status()).isEqualTo(401);
        assertThat(garbage.code()).isEqualTo("unauthenticated");
        assertThat(garbage.text("requestId")).isEqualTo("it-bad-token");
    }

    @Test
    void refreshingReplacesBothTokensAndTheReplacedOneWorksOnceMoreForARetry() {
        SignedIn signedIn = api.register(newEmail());

        Reply second = api.refresh(signedIn.refreshToken());
        assertThat(second.status()).isEqualTo(200);
        assertThat(second.text("refreshToken")).isNotEqualTo(signedIn.refreshToken());
        assertThat(api.get("/api/v1/me", second.text("accessToken")).status()).isEqualTo(200);

        // The phone never got that reply and asks again with the token it still has.
        Reply retry = api.refresh(signedIn.refreshToken());
        assertThat(retry.status()).isEqualTo(200);

        // The token from the lost reply was never used and is no longer good.
        assertThat(api.refresh(second.text("refreshToken")).status()).isEqualTo(401);
        assertThat(api.refresh(retry.text("refreshToken")).status()).isEqualTo(200);
    }

    @Test
    void aReplacedRefreshTokenUsedLaterEndsTheSession() {
        SignedIn signedIn = api.register(newEmail());
        Reply second = api.refresh(signedIn.refreshToken());

        // Long after the retry window, the old token can only come from a copy.
        jdbc.update("update auth_session set rotated_at = now() - interval '10 minutes' where user_id = ?::uuid", signedIn.userId());
        Reply reused = api.refresh(signedIn.refreshToken());
        assertThat(reused.status()).isEqualTo(401);
        assertThat(reused.code()).isEqualTo("invalid_refresh_token");

        // Nobody can tell which holder is the owner, so the session is over for both.
        assertThat(api.refresh(second.text("refreshToken")).status()).isEqualTo(401);
    }

    @Test
    void anExpiredSessionCannotBeRefreshed() {
        SignedIn signedIn = api.register(newEmail());
        jdbc.update("update auth_session set expires_at = now() - interval '1 minute' where user_id = ?::uuid", signedIn.userId());

        assertThat(api.refresh(signedIn.refreshToken()).status()).isEqualTo(401);
        assertThat(api.refresh("not-a-refresh-token").status()).isEqualTo(401);
    }

    @Test
    void signingOutEndsTheSession() {
        SignedIn signedIn = api.register(newEmail());

        Reply out = api.post("/api/v1/auth/logout", Map.of("refreshToken", signedIn.refreshToken()), null);
        assertThat(out.status()).isEqualTo(204);

        assertThat(api.refresh(signedIn.refreshToken()).status()).isEqualTo(401);
        // Signing out twice, or with nonsense, is not an error.
        assertThat(api.post("/api/v1/auth/logout", Map.of("refreshToken", "nonsense"), null).status())
                .isEqualTo(204);
    }

    @Test
    void signedInDevicesAreListedAndCanBeSignedOutOneByOne() {
        String email = newEmail();
        api.requestSignUp(email);
        SignedIn phone = SignedIn.from(api.post(
                "/api/v1/auth/sign-up/confirm",
                Map.of(
                        "email", email,
                        "code", mailer.awaitCode(email, "sign-up code"),
                        "password", PASSWORD,
                        "birthDate", TestApi.BIRTH_DATE,
                        "termsVersion", TestApi.TERMS,
                        "deviceName", "Pixel 9"),
                null,
                "X-Platform", "android",
                "X-App-Version", "1.2.3"));
        SignedIn tablet = api.login(email, PASSWORD);

        Reply list = api.get("/api/v1/me/sessions", phone.accessToken());
        assertThat(list.status()).isEqualTo(200);
        assertThat(list.body()).hasSize(2);
        JsonNode current = find(list.body(), true);
        assertThat(current.get("deviceName").asString()).isEqualTo("Pixel 9");
        assertThat(current.get("platform").asString()).isEqualTo("android");
        assertThat(current.get("appVersion").asString()).isEqualTo("1.2.3");
        String other = find(list.body(), false).get("id").asString();

        assertThat(api.delete("/api/v1/me/sessions/" + other, phone.accessToken()).status()).isEqualTo(204);
        assertThat(api.refresh(tablet.refreshToken()).status()).isEqualTo(401);
        assertThat(api.get("/api/v1/me/sessions", phone.accessToken()).body()).hasSize(1);

        Reply gone = api.delete("/api/v1/me/sessions/" + other, phone.accessToken());
        assertThat(gone.status()).isEqualTo(404);
        assertThat(gone.code()).isEqualTo("session_not_found");
    }

    @Test
    void oneUserCannotSignOutAnothersDevice() {
        SignedIn mine = api.register(newEmail());
        SignedIn theirs = api.register(newEmail());
        String theirSession = api.get("/api/v1/me/sessions", theirs.accessToken())
                .body()
                .get(0)
                .get("id")
                .asString();

        assertThat(api.delete("/api/v1/me/sessions/" + theirSession, mine.accessToken()).status())
                .isEqualTo(404);
        assertThat(api.refresh(theirs.refreshToken()).status()).isEqualTo(200);
    }

    @Test
    void logLinesOfASignedInRequestCarryTheUserAndTheAuthSession(CapturedOutput output) throws Exception {
        SignedIn signedIn = api.register(newEmail());
        String sessionId = api.get("/api/v1/me/sessions", signedIn.accessToken())
                .body()
                .get(0)
                .get("id")
                .asString();

        api.get("/api/v1/me", signedIn.accessToken(), "X-Request-Id", "it-signed-in-1");

        String line = awaitLogLine(output, "\"requestId\":\"it-signed-in-1\"");
        assertThat(line)
                .contains("request completed")
                .contains("\"userId\":\"" + signedIn.userId() + "\"")
                .contains("\"sessionId\":\"" + sessionId + "\"");
    }

    @Test
    void endedSessionsAreRemovedOnceTheRetentionPeriodHasPassed() {
        SignedIn signedIn = api.register(newEmail());
        api.post("/api/v1/auth/logout", Map.of("refreshToken", signedIn.refreshToken()), null);

        sessions.deleteEnded();
        assertThat(sessionCount(signedIn)).isEqualTo(1);

        jdbc.update("update auth_session set revoked_at = now() - interval '31 days' where user_id = ?::uuid", signedIn.userId());
        assertThat(sessions.deleteEnded()).isGreaterThanOrEqualTo(1);
        assertThat(sessionCount(signedIn)).isZero();
    }

    private int sessionCount(SignedIn signedIn) {
        return jdbc.queryForObject(
                "select count(*) from auth_session where user_id = ?::uuid", Integer.class, signedIn.userId());
    }

    private static JsonNode find(JsonNode sessions, boolean current) {
        for (JsonNode session : sessions) {
            if (session.get("current").asBoolean() == current) {
                return session;
            }
        }
        throw new AssertionError("no session with current=" + current + " in " + sessions);
    }

    /** The completion line is written just after the response is sent, so give it a moment. */
    private static String awaitLogLine(CapturedOutput output, String marker) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (Instant.now().isBefore(deadline)) {
            for (String line : output.getOut().split("\\R")) {
                if (line.contains(marker) && line.contains("request completed")) {
                    return line;
                }
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no log line containing " + marker);
    }
}

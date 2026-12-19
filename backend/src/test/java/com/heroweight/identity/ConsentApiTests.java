package com.heroweight.identity;

import static com.heroweight.support.TestApi.BIRTH_DATE;
import static com.heroweight.support.TestApi.PASSWORD;
import static com.heroweight.support.TestApi.TERMS;
import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.support.TestIdentityProvider;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * What section 12 put in front of an account: the minimum age, the terms, the weight a player may
 * tell, the words nobody may go by, and an admin deleting an account for somebody who asked.
 */
@ApiIntegrationTest
class ConsentApiTests {

    // Named in the test profile's heroweight.identity.admin-emails.
    private static final String ADMIN_EMAIL = "reviewer@example.com";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    TestIdentityProvider provider;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AccountPurger purger;

    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
    }

    @Test
    void somebodyTooYoungIsRefusedBeforeACodeIsSent() {
        String email = newEmail();
        // Sixteen tomorrow, even where the day begins first.
        String almost = LocalDate.now(ZoneOffset.ofHours(14)).minusYears(16).plusDays(1).toString();

        Reply asked = api.post("/api/v1/auth/sign-up", Map.of("email", email, "birthDate", almost), null);

        assertThat(asked.status()).isEqualTo(403);
        assertThat(asked.code()).isEqualTo("too_young");
        assertThat(count("pending_sign_up where email = ?", email)).isZero();
        assertThat(mailer.sentTo(email)).isEmpty();
    }

    @Test
    void somebodyWhoTurnsSixteenTodayIsOldEnough() {
        String email = newEmail();
        String today = LocalDate.now(ZoneOffset.ofHours(14)).minusYears(16).toString();

        assertThat(api.post("/api/v1/auth/sign-up", Map.of("email", email, "birthDate", today), null)
                        .status())
                .isEqualTo(202);
    }

    @Test
    void theAccountKeepsThatThePersonWasOldEnoughAndNotTheirBirthDate() {
        String email = newEmail();
        SignedIn player = api.register(email);

        JsonNode me = player.body().get("user");
        assertThat(me.get("ageConfirmed").asBoolean()).isTrue();
        assertThat(me.get("termsAccepted").asBoolean()).isTrue();
        Map<String, Object> row = jdbc.queryForMap("select * from app_user where email = ?", email);
        assertThat(row.get("age_confirmed_at")).isNotNull();
        assertThat(row.get("terms_version")).isEqualTo(TERMS);
        // No column of the account holds the date.
        assertThat(row.values()).noneMatch(value -> value != null && value.toString().startsWith(BIRTH_DATE));
    }

    @Test
    void theAgeIsCheckedAgainWhenTheCodeComesBackAndCostsNoAttempt() {
        String email = newEmail();
        api.requestSignUp(email);
        String code = mailer.awaitCode(email, "sign-up code");

        Reply tooYoung = confirm(email, code, LocalDate.now().minusYears(12).toString(), TERMS);
        assertThat(tooYoung.code()).isEqualTo("too_young");
        Reply otherTerms = confirm(email, code, BIRTH_DATE, "1999-01-01");
        assertThat(otherTerms.status()).isEqualTo(409);
        assertThat(otherTerms.code()).isEqualTo("terms_changed");

        assertThat(count("app_user where email = ?", email)).isZero();
        assertThat(jdbc.queryForObject("select attempts from pending_sign_up where email = ?", Integer.class, email))
                .isZero();
        // The same code still makes the account.
        assertThat(api.confirmSignUp(email, code, PASSWORD).status()).isEqualTo(200);
    }

    @Test
    void aNewPersonSigningInWithGoogleIsAskedForTheSameTwoThings() {
        String subject = UUID.randomUUID().toString();
        String token = provider.googleToken(subject, Map.of("email", newEmail(), "email_verified", true));

        Reply bare = api.post("/api/v1/auth/google", Map.of("idToken", token), null);
        assertThat(bare.status()).isEqualTo(400);
        assertThat(bare.code()).isEqualTo("sign_up_details_required");
        assertThat(count("social_login where subject = ?", subject)).isZero();

        Reply young = api.post(
                "/api/v1/auth/google",
                Map.of("idToken", token, "birthDate", LocalDate.now().minusYears(10).toString(), "termsVersion", TERMS),
                null);
        assertThat(young.code()).isEqualTo("too_young");
        assertThat(count("social_login where subject = ?", subject)).isZero();

        Reply created = api.post(
                "/api/v1/auth/google", Map.of("idToken", token, "birthDate", BIRTH_DATE, "termsVersion", TERMS), null);
        assertThat(created.status()).isEqualTo(200);
        assertThat(created.body().get("user").get("ageConfirmed").asBoolean()).isTrue();

        // Somebody who has an account is not asked again.
        assertThat(api.post("/api/v1/auth/google", Map.of("idToken", token), null).status())
                .isEqualTo(200);
    }

    @Test
    void anAccountFromBeforeTheQuestionsIsAskedThemOnce() {
        String email = newEmail();
        SignedIn player = api.register(email);
        jdbc.update(
                "update app_user set age_confirmed_at = null, terms_version = null, terms_accepted_at = null"
                        + " where email = ?",
                email);

        JsonNode before = api.get("/api/v1/me", player.accessToken()).body();
        assertThat(before.get("ageConfirmed").asBoolean()).isFalse();
        assertThat(before.get("termsAccepted").asBoolean()).isFalse();

        Reply noDate = api.post("/api/v1/me/consent", Map.of("termsVersion", TERMS), player.accessToken());
        assertThat(noDate.code()).isEqualTo("birth_date_required");
        Reply young = api.post(
                "/api/v1/me/consent",
                Map.of("termsVersion", TERMS, "birthDate", LocalDate.now().minusYears(15).toString()),
                player.accessToken());
        assertThat(young.code()).isEqualTo("too_young");
        assertThat(api.get("/api/v1/me", player.accessToken()).body().get("ageConfirmed").asBoolean())
                .isFalse();

        Reply given = api.post(
                "/api/v1/me/consent", Map.of("termsVersion", TERMS, "birthDate", BIRTH_DATE), player.accessToken());
        assertThat(given.status()).isEqualTo(200);
        assertThat(given.body().get("ageConfirmed").asBoolean()).isTrue();
        assertThat(given.body().get("termsAccepted").asBoolean()).isTrue();
    }

    @Test
    void newTermsAreAgreedToWithoutSayingTheAgeAgain() {
        String email = newEmail();
        SignedIn player = api.register(email);
        // As if the terms had changed since this account agreed.
        jdbc.update("update app_user set terms_version = '2020-01-01' where email = ?", email);
        assertThat(api.get("/api/v1/me", player.accessToken()).body().get("termsAccepted").asBoolean())
                .isFalse();

        Reply old = api.post("/api/v1/me/consent", Map.of("termsVersion", "2020-01-01"), player.accessToken());
        assertThat(old.code()).isEqualTo("terms_changed");
        Reply agreed = api.post("/api/v1/me/consent", Map.of("termsVersion", TERMS), player.accessToken());

        assertThat(agreed.status()).isEqualTo(200);
        assertThat(agreed.body().get("termsAccepted").asBoolean()).isTrue();
    }

    @Test
    void aWeightIsKeptOnlyWithThePlayersAgreementAndGoesWhenTheyTakeItBack() {
        String email = newEmail();
        SignedIn player = api.register(email);
        assertThat(player.body().get("user").has("bodyweightKg")).isFalse();

        Reply unasked = api.put("/api/v1/me/bodyweight", Map.of("kg", 82.5), player.accessToken());
        assertThat(unasked.status()).isEqualTo(400);
        assertThat(unasked.code()).isEqualTo("consent_required");

        Reply told = api.put("/api/v1/me/bodyweight", Map.of("kg", 82.5, "consent", true), player.accessToken());
        assertThat(told.status()).isEqualTo(200);
        assertThat(told.body().get("bodyweightKg").asDouble()).isEqualTo(82.5);
        // A new number needs no second agreement.
        Reply changed = api.put("/api/v1/me/bodyweight", Map.of("kg", 81), player.accessToken());
        assertThat(changed.body().get("bodyweightKg").asDouble()).isEqualTo(81.0);

        for (Object impossible : new Object[] {12, 450, 80.25}) {
            Reply refused = api.put("/api/v1/me/bodyweight", Map.of("kg", impossible), player.accessToken());
            assertThat(refused.status()).isEqualTo(400);
            assertThat(refused.code()).isEqualTo("validation_failed");
        }

        Reply removed = api.delete("/api/v1/me/bodyweight", player.accessToken());
        assertThat(removed.status()).isEqualTo(200);
        assertThat(removed.body().has("bodyweightKg")).isFalse();
        Map<String, Object> row = jdbc.queryForMap(
                "select bodyweight_kg, bodyweight_consented_at, bodyweight_updated_at from app_user where email = ?",
                email);
        assertThat(row.values()).containsOnlyNulls();
        // Having taken it back, the next number needs the agreement again.
        assertThat(api.put("/api/v1/me/bodyweight", Map.of("kg", 81), player.accessToken()).code())
                .isEqualTo("consent_required");
    }

    @Test
    void aNameWithAWordNobodyMayUseIsRefused() {
        SignedIn player = api.register(newEmail());

        Reply username = api.patch("/api/v1/me", Map.of("username", "big_f4gg0t_99"), player.accessToken());
        assertThat(username.status()).isEqualTo(400);
        assertThat(username.code()).isEqualTo("wording_refused");
        Reply displayName = api.patch("/api/v1/me", Map.of("displayName", "Total Retard"), player.accessToken());
        assertThat(displayName.code()).isEqualTo("wording_refused");

        // A word that only contains one is a word of its own.
        Reply fine = api.patch("/api/v1/me", Map.of("displayName", "Grape from Scunthorpe"), player.accessToken());
        assertThat(fine.status()).isEqualTo(200);
    }

    @Test
    void anAdminStartsTheDeletionSomebodyAskedForByEmail() {
        SignedIn admin = admin();
        String email = newEmail();
        SignedIn player = api.register(email);

        assertThat(api.post("/api/v1/admin/users/" + player.userId() + "/deletion", null, player.accessToken())
                        .status())
                .isEqualTo(403);
        assertThat(api.post("/api/v1/admin/users/" + admin.userId() + "/deletion", null, admin.accessToken())
                        .code())
                .isEqualTo("cannot_delete_self");

        Reply started = api.post("/api/v1/admin/users/" + player.userId() + "/deletion", null, admin.accessToken());

        assertThat(started.status()).isEqualTo(204);
        assertThat(api.refresh(player.refreshToken()).status()).isEqualTo(401);
        assertThat(mailer.await(email, "will be deleted").text()).contains("sign in before then");
        // The grace period is the person's, whoever started the deletion.
        assertThat(purger.purgeDue()).isZero();
        assertThat(api.login(email, PASSWORD).body().get("accountRestored").asBoolean())
                .isTrue();
    }

    @Test
    void anAccountThatShouldNotExistIsErasedAtTheNextRun() {
        SignedIn admin = admin();
        String email = newEmail();
        SignedIn player = api.register(email);
        Map<String, Object> immediately = new HashMap<>();
        immediately.put("immediately", true);

        Reply started =
                api.post("/api/v1/admin/users/" + player.userId() + "/deletion", immediately, admin.accessToken());

        assertThat(started.status()).isEqualTo(204);
        assertThat(mailer.await(email, "will be deleted").text()).contains("within a day");
        purger.purgeDue();
        assertThat(count("app_user where email = ?", email)).isZero();
    }

    private Reply confirm(String email, String code, String birthDate, String terms) {
        return api.post(
                "/api/v1/auth/sign-up/confirm",
                Map.of("email", email, "code", code, "password", PASSWORD, "birthDate", birthDate, "termsVersion", terms),
                null);
    }

    private SignedIn admin() {
        try {
            return api.login(ADMIN_EMAIL, PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(ADMIN_EMAIL);
        }
    }

    private int count(String tableAndWhere, String value) {
        return jdbc.queryForObject("select count(*) from " + tableAndWhere, Integer.class, value);
    }
}

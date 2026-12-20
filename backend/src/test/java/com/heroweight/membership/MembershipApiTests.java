package com.heroweight.membership;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.AccountPurged;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/** HeroWeight Plus as an admin gives it: who has it, until when, and what becomes of it. */
@ApiIntegrationTest
class MembershipApiTests {

    // Named in the test profile's heroweight.identity.admin-emails. Not the boss: RolesApiTests needs
    // to be the first to sign that one up.
    private static final String ADMIN_EMAIL = "reviewer@example.com";

    private static final String MINE = "/api/v1/me/membership";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Memberships memberships;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    TransactionTemplate transaction;

    TestApi api;
    SignedIn player;
    SignedIn admin;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
        admin = admin();
    }

    @Test
    void looksFollowTheWearersRightsAndRestoreWithoutAnotherWrite() {
        String me = "/api/v1/me";
        String token = player.accessToken();
        String page = "/api/v1/players/" + player.userId();
        Map<String, String> looks = Map.of("avatar", "inferno", "cardStyle", "frozen");
        assertThat(api.patch(me, Map.of("avatar", "fox", "cardStyle", "tide"), token).status()).isEqualTo(200);
        assertThat(api.patch(me, looks, token).status()).isEqualTo(402);
        assertThat(api.patch(me, Map.of("cardStyle", "made-up"), token).status()).isEqualTo(400);

        give(player, Tier.LITE, inDays(2));
        assertThat(api.patch(me, looks, token).status()).isEqualTo(402);
        assertThat(api.patch(me, Map.of("avatar", "inferno"), token).status()).isEqualTo(200);
        give(player, Tier.PLUS, inDays(2));
        assertThat(api.patch(me, Map.of("avatar", "summit"), token).status()).isEqualTo(403);
        assertThat(api.patch(me, looks, token).status()).isEqualTo(200);
        JsonNode visible = api.get(page, admin.accessToken()).body().get("face");
        assertThat(visible.get("cardStyle").asString()).isEqualTo("frozen");
        assertThat(visible.get("avatar").asString()).isEqualTo("inferno");

        api.delete(onAdmin(player.userId()), admin.accessToken());
        JsonNode basic = api.get(page, admin.accessToken()).body().get("face");
        assertThat(basic.get("avatar").asString()).isEqualTo("fox");
        assertThat(basic.get("cardStyle").asString()).isEqualTo("tide");
        give(player, Tier.MAX, inDays(2));
        assertThat(api.get(me, token).body().get("face")).isEqualTo(visible);
    }

    @Test
    void aPlayerStartsWithoutPlus() {
        Reply mine = api.get(MINE, player.accessToken());

        assertThat(mine.status()).isEqualTo(200);
        // Switched on in the test profile.
        assertThat(mine.body().get("shown").asBoolean()).isTrue();
        assertThat(mine.body().get("active").asBoolean()).isFalse();
        assertThat(mine.body().has("until")).isFalse();
        assertThat(mine.body().has("tier")).isFalse();
        assertThat(memberships.tierOf(id(player))).isEmpty();
        assertThat(api.get(MINE, null).status()).isEqualTo(401);

        assertThat(memberships.isMember(id(player))).isFalse();
        assertThatExceptionOfType(ApiException.class)
                .isThrownBy(() -> memberships.require(id(player)))
                .satisfies(refused -> {
                    assertThat(refused.getStatusCode().value()).isEqualTo(402);
                    assertThat(refused.code()).isEqualTo("membership_required");
                });
    }

    @Test
    void anAdminGivesPlusUntilADateAndCanMoveIt() {
        Instant inAMonth = inDays(30);
        Reply given = give(player, inAMonth);

        assertThat(given.status()).isEqualTo(200);
        assertThat(given.body().get("active").asBoolean()).isTrue();
        JsonNode mine = api.get(MINE, player.accessToken()).body();
        assertThat(mine.get("active").asBoolean()).isTrue();
        assertThat(Instant.parse(mine.get("until").asString())).isEqualTo(inAMonth);
        assertThat(memberships.isMember(id(player))).isTrue();
        assertThatCode(() -> memberships.require(id(player))).doesNotThrowAnyException();

        // The later word counts, also when it is shorter.
        Instant inAWeek = inDays(7);
        give(player, inAWeek);
        assertThat(Instant.parse(api.get(onAdmin(player.userId()), admin.accessToken()).text("until")))
                .isEqualTo(inAWeek);
    }

    @Test
    void anAdminGivesOneOfThreeTiers() {
        for (Tier tier : Tier.values()) {
            give(player, tier, inDays(30));

            assertThat(api.get(MINE, player.accessToken()).text("tier")).isEqualTo(tier.name());
            assertThat(memberships.tierOf(id(player))).contains(tier);
            // What every tier has is asked for by this, so each of them gets through.
            assertThatCode(() -> memberships.require(id(player))).doesNotThrowAnyException();
        }

        Map<String, String> unheardOf = Map.of("tier", "GOLD", "until", inDays(5).toString());
        assertThat(api.put(onAdmin(player.userId()), unheardOf, admin.accessToken()).status())
                .isEqualTo(400);
        Map<String, String> noTier = Map.of("until", inDays(5).toString());
        assertThat(api.put(onAdmin(player.userId()), noTier, admin.accessToken()).status())
                .isEqualTo(400);
        assertThat(memberships.tierOf(id(player))).contains(Tier.MAX);
    }

    @Test
    void plusEndsWhenItsDayHasPassed() {
        give(player, inDays(30));
        jdbc.update(
                "update membership set granted_until = now() - interval '1 second' where id = ?::uuid",
                player.userId());

        JsonNode mine = api.get(MINE, player.accessToken()).body();
        assertThat(mine.get("active").asBoolean()).isFalse();
        assertThat(mine.has("until")).isTrue();
        // Which one it was is still told, and gives nothing.
        assertThat(mine.get("tier").asString()).isEqualTo("PLUS");
        assertThat(memberships.tierOf(id(player))).isEmpty();
        assertThat(memberships.isMember(id(player))).isFalse();
    }

    @Test
    void anAdminEndsPlusAtOnce() {
        give(player, inDays(30));

        Reply ended = api.delete(onAdmin(player.userId()), admin.accessToken());
        assertThat(ended.status()).isEqualTo(200);
        assertThat(ended.body().get("active").asBoolean()).isFalse();
        assertThat(memberships.isMember(id(player))).isFalse();

        // Again, and for somebody who never had it: nothing changes, and no end is made up.
        String until = ended.text("until");
        assertThat(api.delete(onAdmin(player.userId()), admin.accessToken()).text("until")).isEqualTo(until);
        SignedIn other = api.register(newEmail());
        assertThat(api.delete(onAdmin(other.userId()), admin.accessToken()).body().has("until"))
                .isFalse();
    }

    @Test
    void aGrantNeedsAnAccountAndAnEndThatMakesSense() {
        assertThat(give(player, inDays(-1)).code()).isEqualTo("invalid_end");
        assertThat(give(player, inDays(4000)).code()).isEqualTo("invalid_end");
        assertThat(api.put(onAdmin(player.userId()), Map.of(), admin.accessToken()).status())
                .isEqualTo(400);
        String nobody = Ids.newId().toString();
        assertThat(api.put(onAdmin(nobody), until(inDays(5)), admin.accessToken()).code())
                .isEqualTo("user_not_found");
        assertThat(api.get(onAdmin(nobody), admin.accessToken()).code()).isEqualTo("user_not_found");
        assertThat(api.delete(onAdmin(nobody), admin.accessToken()).code()).isEqualTo("user_not_found");
    }

    @Test
    void nobodyGivesThemselvesPlus() {
        String path = onAdmin(player.userId());
        assertThat(api.get(path, player.accessToken()).status()).isEqualTo(403);
        assertThat(api.put(path, until(inDays(5)), player.accessToken()).status()).isEqualTo(403);
        assertThat(api.delete(path, player.accessToken()).status()).isEqualTo(403);
        assertThat(api.put(path, until(inDays(5)), null).status()).isEqualTo(401);
        assertThat(memberships.isMember(id(player))).isFalse();
    }

    @Test
    void theExportSaysWhichAndUntilWhenAndNotWhichAdmin() {
        give(player, inDays(30));

        JsonNode kept = api.get("/api/v1/me/export", player.accessToken())
                .body()
                .get("data")
                .get("membership");

        assertThat(kept).hasSize(1);
        assertThat(kept.get(0).has("granted_until")).isTrue();
        assertThat(kept.get(0).get("granted_tier").asString()).isEqualTo("PLUS");
        assertThat(kept.toString()).doesNotContain(admin.userId());
    }

    @Test
    void thePurgeOfAnAccountErasesItsMembershipOnly() {
        SignedIn other = api.register(newEmail());
        give(player, inDays(30));
        give(other, inDays(30));

        AccountPurged purged = new AccountPurged(id(player));
        transaction.executeWithoutResult(status -> events.publishEvent(purged));
        await(player.userId());
        // The event can arrive twice.
        transaction.executeWithoutResult(status -> events.publishEvent(purged));

        assertThat(memberships.isMember(id(other))).isTrue();
    }

    private void await(String userId) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(8));
        while (jdbc.queryForObject("select count(*) from membership where id = ?::uuid", Long.class, userId) > 0) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("the membership is still there after 8 seconds");
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }

    private Reply give(SignedIn to, Instant end) {
        return give(to, Tier.PLUS, end);
    }

    private Reply give(SignedIn to, Tier tier, Instant end) {
        return api.put(
                onAdmin(to.userId()), Map.of("tier", tier.name(), "until", end.toString()), admin.accessToken());
    }

    private static Map<String, String> until(Instant end) {
        return Map.of("tier", "PLUS", "until", end.toString());
    }

    /** A midnight, which the database keeps exactly. */
    private static Instant inDays(int days) {
        return Instant.now().truncatedTo(ChronoUnit.DAYS).plus(Duration.ofDays(days));
    }

    private static String onAdmin(String userId) {
        return "/api/v1/admin/memberships/" + userId;
    }

    private static UUID id(SignedIn who) {
        return UUID.fromString(who.userId());
    }

    private SignedIn admin() {
        try {
            return api.login(ADMIN_EMAIL, TestApi.PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(ADMIN_EMAIL);
        }
    }
}

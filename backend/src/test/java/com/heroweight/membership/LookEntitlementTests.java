package com.heroweight.membership;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.SupporterAvatars;
import com.heroweight.platform.ApiException;
import com.heroweight.progression.card.CardStyleAccess;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

/** Who may have the looks of HeroWeight Plus, whatever looks there are. */
@ApiIntegrationTest
class LookEntitlementTests {

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SupporterAvatars supporterAvatars;

    @Autowired
    CardStyleAccess cardStyles;

    TestApi api;
    SignedIn player;
    UUID id;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
        id = UUID.fromString(player.userId());
    }

    @Test
    void everyTierMayWearASupporterAvatarAndNobodyElse() {
        refuses(() -> supporterAvatars.require(id));
        for (Tier tier : Tier.values()) {
            has(tier);
            assertThatCode(() -> supporterAvatars.require(id)).as(tier.name()).doesNotThrowAnyException();
        }
        plusEnds();
        refuses(() -> supporterAvatars.require(id));
    }

    @Test
    void cardStylesComeWithPlusAndPlusMaxAndNotWithPlusLite() {
        refuses(() -> cardStyles.require(id));
        assertThat(cardStyles.allows(id)).isFalse();
        has(Tier.LITE);
        refuses(() -> cardStyles.require(id));
        assertThat(cardStyles.allows(id)).isFalse();

        for (Tier tier : new Tier[] {Tier.PLUS, Tier.MAX}) {
            has(tier);
            assertThatCode(() -> cardStyles.require(id)).as(tier.name()).doesNotThrowAnyException();
            assertThat(cardStyles.allows(id)).as(tier.name()).isTrue();
        }
        plusEnds();
        refuses(() -> cardStyles.require(id));
        assertThat(cardStyles.allows(id)).isFalse();
    }

    @Test
    void aSupporterAvatarIsRefusedWithoutPlusAndAFreeOneNever() {
        assertThat(wear("fox").status()).isEqualTo(200);
        Reply refused = wear("supporter-any");
        assertThat(refused.status()).isEqualTo(402);
        assertThat(refused.code()).isEqualTo("membership_required");
        assertThat(avatar()).isEqualTo("fox");

        has(Tier.PLUS);
        assertThat(wear("supporter-any").status()).isEqualTo(200);
        assertThat(avatar()).isEqualTo("supporter-any");
    }

    @Test
    void aSupporterAvatarStaysOnWhenPlusEndsUntilItIsChanged() {
        has(Tier.PLUS);
        wear("supporter-any");
        plusEnds();

        assertThat(avatar()).isEqualTo("supporter-any");
        // The one that is on can be chosen again, in place of a picture. Another cannot.
        assertThat(wear("supporter-any").status()).isEqualTo(200);
        assertThat(wear("supporter-other").status()).isEqualTo(402);
        assertThat(wear("fox").status()).isEqualTo(200);
        assertThat(wear("supporter-any").status()).isEqualTo(402);
    }

    private static void refuses(ThrowingCallable asked) {
        assertThatExceptionOfType(ApiException.class).isThrownBy(asked).satisfies(refused -> {
            assertThat(refused.getStatusCode().value()).isEqualTo(402);
            assertThat(refused.code()).isEqualTo("membership_required");
        });
    }

    private Reply wear(String avatar) {
        return api.patch("/api/v1/me", Map.of("avatar", avatar), player.accessToken());
    }

    private String avatar() {
        return api.get("/api/v1/me", player.accessToken())
                .body()
                .get("face")
                .get("avatar")
                .asString();
    }

    /** How an admin gives it is in MembershipApiTests. */
    private void has(Tier tier) {
        jdbc.update(
                """
                insert into membership (id, granted_tier, granted_until, granted_by, granted_at)
                values (?, ?, now() + interval '30 days', ?, now())
                on conflict (id) do update
                set granted_tier = excluded.granted_tier, granted_until = excluded.granted_until
                """,
                id,
                tier.name(),
                id);
    }

    private void plusEnds() {
        jdbc.update("update membership set granted_until = now() - interval '1 second' where id = ?", id);
    }
}

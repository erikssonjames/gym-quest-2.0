package com.heroweight.notifications;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.notifications.push.PushDelivery;
import com.heroweight.notifications.push.PushSender;
import com.heroweight.platform.Ids;
import com.heroweight.quests.RewardEarned;
import com.heroweight.quests.RewardKind;
import com.heroweight.social.feed.Posting;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.RecordingPushSender;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Notifications from the outside: what players do to each other and what reviewers decide ends up
 * in a list, once, and is pushed to the phones that are signed in. The push service is played by
 * {@link RecordingPushSender}.
 */
@ApiIntegrationTest
class NotificationsApiTests {

    // Named in the test profile's heroweight.identity.admin-emails.
    private static final String REVIEWER_EMAIL = "reviewer@example.com";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    RecordingPushSender pushes;

    @Autowired
    PushDelivery delivery;

    @Autowired
    Posting posting;

    @Autowired
    ApplicationEventPublisher publisher;

    @Autowired
    TransactionTemplate transaction;

    @Autowired
    AccountPurger purger;

    @Autowired
    JdbcTemplate jdbc;

    TestApi api;
    SignedIn ada;
    SignedIn ben;
    String adaName;
    String benName;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        ada = api.register(newEmail());
        ben = api.register(newEmail());
        adaName = named(ada);
        benName = named(ben);
    }

    @Test
    void whatPlayersDoToEachOtherIsListedOnceAndPushedToThePhone() {
        String phone = token("ada");
        register(ada, Ids.newId().toString(), phone);

        // Ben follows Ada: she is told, in the list and on the phone.
        api.put("/api/v1/players/" + ada.userId() + "/follow", null, ben.accessToken());
        await(() -> notifications(ada).size() == 1);
        JsonNode followed = notifications(ada).getFirst();
        assertThat(followed.get("kind").asString()).isEqualTo("NEW_FOLLOWER");
        assertThat(followed.get("text").asString()).isEqualTo(benName + " follows you.");
        assertThat(followed.get("actorId").asString()).isEqualTo(ben.userId());
        assertThat(followed.get("target").asString()).isEqualTo("PLAYER");
        assertThat(followed.get("targetId").asString()).isEqualTo(ben.userId());
        assertThat(followed.get("read").asBoolean()).isFalse();
        PushSender.Message push = pushes.await(phone, "follows you");
        assertThat(push.title()).isEqualTo("New follower");
        assertThat(push.body()).isEqualTo(benName + " follows you.");
        assertThat(push.data())
                .containsEntry("target", "PLAYER")
                .containsEntry("targetId", ben.userId())
                .containsEntry("notificationId", followed.get("id").asString());
        // Nobody is told about what they did themselves.
        assertThat(notifications(ben)).isEmpty();

        // Following again after taking it back tells her nothing new.
        api.delete("/api/v1/players/" + ada.userId() + "/follow", ben.accessToken());
        api.put("/api/v1/players/" + ada.userId() + "/follow", null, ben.accessToken());

        // A reaction and a comment on her post.
        String post = post(ada, "Granite, tier 1");
        api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "FIRE"), ben.accessToken());
        api.delete("/api/v1/feed/posts/" + post + "/reaction", ben.accessToken());
        api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "STRONG"), ben.accessToken());
        String comment = Ids.newId().toString();
        api.put(
                "/api/v1/feed/posts/" + post + "/comments/" + comment,
                Map.of("text", "That took a while,\nwell done."),
                ben.accessToken());
        // What she does under her own post tells nobody anything.
        api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "FIRE"), ada.accessToken());
        api.put("/api/v1/feed/posts/" + post + "/comments/" + Ids.newId(), Map.of("text", "Thanks!"), ada.accessToken());

        // The badge itself told her too; of the rest there is one each.
        await(() -> notifications(ada).size() == 4);
        assertThat(texts(ada))
                .containsExactlyInAnyOrder(
                        benName + " follows you.",
                        "You reached Granite, tier 1. +100 XP.",
                        benName + " reacted to your post \"Earned the badge Granite, tier 1\".",
                        benName + " commented: \"That took a while, well done.\"");
        JsonNode commented = notifications(ada).stream()
                .filter(one -> one.get("kind").asString().equals("COMMENT"))
                .findFirst()
                .orElseThrow();
        assertThat(commented.get("target").asString()).isEqualTo("POST");
        assertThat(commented.get("targetId").asString()).isEqualTo(post);
        assertThat(pushes.await(phone, "commented").title()).isEqualTo("New comment");
        assertThat(pushes.await(phone, "reacted").title()).isEqualTo("New reaction");
        assertThat(pushes.await(phone, "You reached").title()).isEqualTo("Badge tier reached");
        assertThat(pushes.sentTo(phone)).hasSize(4);

        // Read up to the newest, nothing is unread; what comes afterwards is.
        assertThat(api.get("/api/v1/notifications/unread", ada.accessToken()).body().get("unread").asInt())
                .isEqualTo(4);
        String newest = notifications(ada).getFirst().get("id").asString();
        Reply read = api.put("/api/v1/notifications/read", Map.of("upTo", newest), ada.accessToken());
        assertThat(read.body().get("unread").asInt()).isZero();
        assertThat(notifications(ada)).allMatch(one -> one.get("read").asBoolean());
        // Nobody reads somebody else's.
        assertThat(notifications(ben)).isEmpty();
    }

    @Test
    void aPrivateAccountHearsOfARequestAndTheOneWhoAskedOfTheAnswer() {
        api.put("/api/v1/social/settings", Map.of("privateAccount", true), ada.accessToken());
        api.put("/api/v1/players/" + ada.userId() + "/follow", null, ben.accessToken());
        await(() -> notifications(ada).size() == 1);
        assertThat(notifications(ada).getFirst().get("kind").asString()).isEqualTo("FOLLOW_REQUEST");
        assertThat(notifications(ada).getFirst().get("text").asString()).isEqualTo(benName + " wants to follow you.");
        assertThat(notifications(ada).getFirst().get("target").asString()).isEqualTo("FOLLOW_REQUESTS");
        assertThat(notifications(ada).getFirst().has("targetId")).isFalse();

        api.put("/api/v1/social/follow-requests/" + ben.userId(), null, ada.accessToken());
        await(() -> notifications(ben).size() == 1);
        assertThat(notifications(ben).getFirst().get("kind").asString()).isEqualTo("FOLLOW_ACCEPTED");
        assertThat(notifications(ben).getFirst().get("text").asString())
                .isEqualTo(adaName + " accepted your request. You follow them now.");
        assertThat(notifications(ben).getFirst().get("targetId").asString()).isEqualTo(ada.userId());
        // Ada accepted it herself, and is told nothing more.
        assertThat(notifications(ada)).hasSize(1);
    }

    @Test
    void aPushGoesToPhonesThatAreSignedInAndWantIt() {
        // Two phones, one of which signs out.
        SignedIn tablet = api.login(emailOf(ada), TestApi.PASSWORD);
        String phone = token("phone");
        String other = token("tablet");
        register(ada, Ids.newId().toString(), phone);
        String tabletId = Ids.newId().toString();
        register(tablet, tabletId, other);
        assertThat(api.put(
                                "/api/v1/notifications/devices/" + Ids.newId(),
                                Map.of("token", "not-a-token", "platform", "IOS"),
                                ada.accessToken())
                        .code())
                .isEqualTo("invalid_push_token");

        api.put("/api/v1/players/" + ada.userId() + "/follow", null, ben.accessToken());
        pushes.await(phone, "follows you");
        pushes.await(other, "follows you");

        // The tablet is signed out without saying goodbye: nothing more goes to it.
        assertThat(api.post("/api/v1/auth/logout", Map.of("refreshToken", tablet.refreshToken()), null).status())
                .isEqualTo(204);
        String post = post(ada, "Granite, tier 1");
        pushes.await(phone, "You reached Granite");
        assertThat(pushes.sentTo(other)).hasSize(1);

        // A group that is switched off is listed, not pushed.
        Reply settings = api.get("/api/v1/notifications/settings", ada.accessToken());
        assertThat(settings.body().get("reactions").asBoolean()).isTrue();
        Reply changed = api.put(
                "/api/v1/notifications/settings",
                Map.of("follows", true, "reactions", false, "comments", true, "rewards", true, "reviews", true),
                ada.accessToken());
        assertThat(changed.body().get("reactions").asBoolean()).isFalse();
        assertThat(changed.body().get("comments").asBoolean()).isTrue();
        api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "FIRE"), ben.accessToken());
        api.put("/api/v1/feed/posts/" + post + "/comments/" + Ids.newId(), Map.of("text", "Nice."), ben.accessToken());
        pushes.await(phone, "commented");
        await(() -> texts(ada).stream().anyMatch(text -> text.contains("reacted")));
        assertThat(pushes.sentTo(phone)).noneMatch(push -> push.body().contains("reacted"));

        // A phone that signs out properly takes itself off the list.
        String phoneId = jdbc.queryForObject("select id from push_device where token = ?", String.class, phone);
        assertThat(api.delete("/api/v1/notifications/devices/" + phoneId, ben.accessToken()).status())
                .isEqualTo(204);
        assertThat(count("push_device where id = ?::uuid", phoneId)).isEqualTo(1);
        assertThat(api.delete("/api/v1/notifications/devices/" + phoneId, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(count("push_device where id = ?::uuid", phoneId)).isZero();
        assertThat(count("push_device where id = ?::uuid", tabletId)).isEqualTo(1);
    }

    @Test
    void aPhoneThePushServiceNoLongerKnowsIsForgotten() {
        // One is turned away when the push is sent, the other is reported a while later.
        String refused = Ids.newId().toString();
        String lapsed = Ids.newId().toString();
        String fine = Ids.newId().toString();
        register(ada, refused, token("refused"));
        register(ada, lapsed, token("lapsed"));
        String working = token("fine");
        register(ada, fine, working);

        api.put("/api/v1/players/" + ada.userId() + "/follow", null, ben.accessToken());
        pushes.await(working, "follows you");
        await(() -> count("push_device where id = ?::uuid", refused) == 0);
        assertThat(count("push_device where id = ?::uuid", lapsed)).isEqualTo(1);
        await(() -> count("push_ticket where device_id = ?::uuid", lapsed) == 1
                && count("push_ticket where device_id = ?::uuid", fine) == 1);

        delivery.checkReceipts();
        assertThat(count("push_device where id = ?::uuid", lapsed)).isZero();
        assertThat(count("push_device where id = ?::uuid", fine)).isEqualTo(1);
        // A receipt is asked for once.
        assertThat(count("push_ticket where device_id = ?::uuid", fine)).isZero();

        // The app was installed again: the same token under a new name is one phone.
        String again = Ids.newId().toString();
        register(ada, again, working);
        assertThat(count("push_device where id = ?::uuid", fine)).isZero();
        assertThat(count("push_device where token = ?", working)).isEqualTo(1);
        // Somebody else signs in on that phone: it is theirs from then on.
        register(ben, again, working);
        assertThat(jdbc.queryForObject("select user_id::text from push_device where id = ?::uuid", String.class, again))
                .isEqualTo(ben.userId());
    }

    @Test
    void whatAReviewerDecidesIsToldToThePlayer() {
        SignedIn reviewer = reviewer();
        UUID user = UUID.fromString(ada.userId());
        UUID submission = Ids.newId();

        publish(new com.heroweight.moderation.ReviewDecided(
                com.heroweight.moderation.ReviewKind.RECORD_VIDEO,
                submission,
                user,
                false,
                UUID.fromString(reviewer.userId()),
                "The plates cannot be counted.",
                null));
        publish(new com.heroweight.moderation.ReviewDecided(
                com.heroweight.moderation.ReviewKind.QUEST_VIDEO,
                Ids.newId(),
                user,
                true,
                UUID.fromString(reviewer.userId()),
                null,
                null));
        // A report that was decided is not the reported player's business.
        publish(new com.heroweight.moderation.ReviewDecided(
                com.heroweight.moderation.ReviewKind.REPORT, Ids.newId(), user, true, UUID.fromString(reviewer.userId()), null, null));
        await(() -> notifications(ada).size() == 2);
        assertThat(texts(ada))
                .containsExactlyInAnyOrder(
                        "Your video for a leaderboard was turned down. The reviewer wrote: \"The plates cannot be counted.\"",
                        "Your video for a skill quest was accepted. The quest can be claimed.");
        JsonNode accepted = notifications(ada).stream()
                .filter(one -> one.get("target").asString().equals("QUESTS"))
                .findFirst()
                .orElseThrow();
        assertThat(accepted.get("kind").asString()).isEqualTo("REVIEW");
        assertThat(accepted.has("actorId")).isFalse();

        // A sanction, and its lifting.
        String sanction = Ids.newId().toString();
        assertThat(api.put(
                                "/api/v1/admin/sanctions/" + sanction,
                                Map.of("userId", ada.userId(), "kind", "LEADERBOARD_EXCLUSION", "reason", "Made-up lifts."),
                                reviewer.accessToken())
                        .status())
                .isEqualTo(200);
        await(() -> texts(ada).contains("A reviewer has left you out of leaderboards."));
        assertThat(api.put("/api/v1/admin/sanctions/" + sanction + "/lifting", Map.of(), reviewer.accessToken())
                        .status())
                .isEqualTo(204);
        await(() -> texts(ada).contains("You are back on the leaderboards."));
        assertThat(notifications(ada).getFirst().get("kind").asString()).isEqualTo("SANCTION");
        assertThat(notifications(ada).getFirst().get("target").asString()).isEqualTo("STANDING");
    }

    @Test
    void purgingAnAccountErasesWhatItWasToldAndWhatWasToldAboutIt() {
        register(ada, Ids.newId().toString(), token("purged"));
        api.put("/api/v1/players/" + ada.userId() + "/follow", null, ben.accessToken());
        api.put("/api/v1/players/" + ben.userId() + "/follow", null, ada.accessToken());
        api.put(
                "/api/v1/notifications/settings",
                Map.of("follows", false, "reactions", true, "comments", true, "rewards", true, "reviews", true),
                ada.accessToken());
        await(() -> notifications(ada).size() == 1 && notifications(ben).size() == 1);

        assertThat(api.delete("/api/v1/me", ada.accessToken()).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", ada.userId());
        purger.purgeDue();

        await(() -> count("notification where user_id = ?::uuid", ada.userId()) == 0
                && count("notification where actor_id = ?::uuid", ada.userId()) == 0
                && count("notification_settings where id = ?::uuid", ada.userId()) == 0
                && count("push_device where user_id = ?::uuid", ada.userId()) == 0);
        assertThat(notifications(ben)).isEmpty();
    }

    /** Publishes another module's event the way that module would: inside a transaction. */
    private void publish(Object event) {
        transaction.executeWithoutResult(status -> publisher.publishEvent(event));
    }

    private static String token(String name) {
        return "ExponentPushToken[%s-%s]".formatted(name, UUID.randomUUID().toString().substring(0, 13));
    }

    private void register(SignedIn user, String deviceId, String token) {
        assertThat(api.put(
                                "/api/v1/notifications/devices/" + deviceId,
                                Map.of("token", token, "platform", "ANDROID"),
                                user.accessToken())
                        .status())
                .isEqualTo(204);
    }

    private String emailOf(SignedIn user) {
        return user.body().get("user").get("email").asString();
    }

    /** Gives the player a name to be listed under, and returns it. */
    private String named(SignedIn user) {
        String name = "lifter_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        assertThat(api.patch("/api/v1/me", Map.of("username", name), user.accessToken()).status())
                .isEqualTo(200);
        return name;
    }

    /** Puts a post on the player's feed by handing them a badge's tier, as quests would, and returns its id. */
    private String post(SignedIn user, String badge) {
        UUID reward = Ids.newId();
        publish(new RewardEarned(
                reward, RewardKind.BADGE, UUID.fromString(user.userId()), badge, 100, null, Instant.now(), true));
        await(() -> count("feed_post where subject_id = ?::uuid", reward.toString()) == 1);
        return jdbc.queryForObject("select id from feed_post where subject_id = ?", String.class, reward);
    }

    /** The player's notifications, the newest first. */
    private List<JsonNode> notifications(SignedIn user) {
        Reply page = api.get("/api/v1/notifications", user.accessToken());
        assertThat(page.status()).isEqualTo(200);
        List<JsonNode> notifications = new ArrayList<>();
        page.body().get("notifications").forEach(notifications::add);
        return notifications;
    }

    private List<String> texts(SignedIn user) {
        return notifications(user).stream().map(one -> one.get("text").asString()).toList();
    }

    /** The admin of this test class. Whichever test needs them first signs them up. */
    private SignedIn reviewer() {
        try {
            return api.login(REVIEWER_EMAIL, TestApi.PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(REVIEWER_EMAIL);
        }
    }

    private int count(String tableAndWhere, String id) {
        return jdbc.queryForObject("select count(*) from " + tableAndWhere, Integer.class, id);
    }

    private static void await(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("still not true after 5 seconds");
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }
}

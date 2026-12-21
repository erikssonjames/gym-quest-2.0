package com.heroweight.social;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.platform.Ids;
import com.heroweight.progression.LevelReached;
import com.heroweight.quests.RewardEarned;
import com.heroweight.quests.RewardKind;
import com.heroweight.social.feed.Posting;
import com.heroweight.social.feed.Withheld;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Social from the outside: following, private accounts and blocks, the feed with what posts
 * itself and what is shared, reactions, comments and reports. What other modules report that is
 * not easily staged over HTTP (a level-up at an exact level, a reward that is withdrawn) is handed
 * to the feed directly.
 */
@ApiIntegrationTest
class SocialApiTests {

    // Named in the test profile's heroweight.identity.admin-emails.
    private static final String REVIEWER_EMAIL = "reviewer@example.com";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AccountPurger purger;

    @Autowired
    Posting posting;

    TestApi api;
    SignedIn ada;
    SignedIn ben;
    String adaName;
    String benName;
    Map<String, String> exercises;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        ada = api.register(newEmail());
        ben = api.register(newEmail());
        adaName = named(ada);
        benName = named(ben);
        exercises = new HashMap<>();
        for (JsonNode exercise : api.get("/api/v1/exercises", ada.accessToken()).body()) {
            exercises.put(exercise.get("slug").asString(), exercise.get("id").asString());
        }
    }

    @Test
    void followingIsOneWayAndAPrivateAccountIsAsked() {
        // A public account is followed at once, and that says nothing about the other direction.
        Reply followed = api.put("/api/v1/players/" + ben.userId() + "/follow", null, ada.accessToken());
        assertThat(followed.status()).isEqualTo(200);
        assertThat(followed.text("relation")).isEqualTo("FOLLOWING");
        assertThat(followed.body().get("followers").asInt()).isEqualTo(1);
        assertThat(followed.body().get("followsMe").asBoolean()).isFalse();
        assertThat(followed.body().get("visible").asBoolean()).isTrue();
        // Again changes nothing.
        assertThat(api.put("/api/v1/players/" + ben.userId() + "/follow", null, ada.accessToken())
                        .body()
                        .get("followers")
                        .asInt())
                .isEqualTo(1);
        JsonNode adaSeenByBen = page(ben, ada);
        assertThat(adaSeenByBen.get("relation").asString()).isEqualTo("NONE");
        assertThat(adaSeenByBen.get("followsMe").asBoolean()).isTrue();
        assertThat(adaSeenByBen.get("following").asInt()).isEqualTo(1);
        assertThat(adaSeenByBen.get("username").asString()).isEqualTo(adaName);
        assertThat(adaSeenByBen.get("level").asInt()).isEqualTo(1);
        assertThat(adaSeenByBen.get("rankId").asString()).isEqualTo("novice");
        assertThat(names(api.get("/api/v1/players/" + ben.userId() + "/followers", ben.accessToken())))
                .containsExactly(adaName);
        assertThat(names(api.get("/api/v1/players/" + ada.userId() + "/following", ben.accessToken())))
                .containsExactly(benName);

        assertThat(api.put("/api/v1/players/" + ada.userId() + "/follow", null, ada.accessToken()).code())
                .isEqualTo("cannot_follow_self");
        assertThat(api.put("/api/v1/players/" + Ids.newId() + "/follow", null, ada.accessToken()).code())
                .isEqualTo("player_not_found");

        // Found by the start of the name, without the reader.
        assertThat(names(api.get("/api/v1/players?username=" + benName.substring(0, 12), ada.accessToken())))
                .containsExactly(benName);
        assertThat(names(api.get("/api/v1/players?username=" + adaName, ada.accessToken()))).isEmpty();

        // A private account is asked, and shows nothing until it has said yes.
        SignedIn cleo = api.register(newEmail());
        String cleoName = named(cleo);
        Reply settings = api.put("/api/v1/social/settings", Map.of("privateAccount", true), cleo.accessToken());
        assertThat(settings.status()).isEqualTo(200);
        assertThat(settings.body().get("privateAccount").asBoolean()).isTrue();
        Reply asked = api.put("/api/v1/players/" + cleo.userId() + "/follow", null, ada.accessToken());
        assertThat(asked.text("relation")).isEqualTo("REQUESTED");
        assertThat(asked.body().get("privateAccount").asBoolean()).isTrue();
        assertThat(asked.body().get("visible").asBoolean()).isFalse();
        assertThat(asked.body().get("followers").asInt()).isZero();
        assertThat(api.get("/api/v1/players/" + cleo.userId() + "/posts", ada.accessToken()).code())
                .isEqualTo("account_private");
        assertThat(api.get("/api/v1/players/" + cleo.userId() + "/followers", ada.accessToken()).code())
                .isEqualTo("account_private");

        Reply requests = api.get("/api/v1/social/follow-requests", cleo.accessToken());
        assertThat(requests.body()).hasSize(1);
        assertThat(requests.body().get(0).get("player").get("username").asString()).isEqualTo(adaName);
        assertThat(api.get("/api/v1/social/settings", cleo.accessToken()).body().get("followRequests").asInt())
                .isEqualTo(1);
        assertThat(api.put("/api/v1/social/follow-requests/" + ben.userId(), null, cleo.accessToken()).code())
                .isEqualTo("request_not_found");
        assertThat(api.put("/api/v1/social/follow-requests/" + ada.userId(), null, cleo.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.put("/api/v1/social/follow-requests/" + ada.userId(), null, cleo.accessToken()).status())
                .isEqualTo(204);
        assertThat(page(ada, cleo).get("relation").asString()).isEqualTo("FOLLOWING");
        assertThat(page(ada, cleo).get("visible").asBoolean()).isTrue();
        assertThat(api.get("/api/v1/players/" + cleo.userId() + "/posts", ada.accessToken()).status())
                .isEqualTo(200);

        // The owner of an account can show a follower out; a request is turned down the same way.
        assertThat(api.delete("/api/v1/players/" + ada.userId() + "/follower", cleo.accessToken()).status())
                .isEqualTo(204);
        assertThat(page(ada, cleo).get("relation").asString()).isEqualTo("NONE");
        assertThat(api.put("/api/v1/players/" + cleo.userId() + "/follow", null, ben.accessToken()).text("relation"))
                .isEqualTo("REQUESTED");
        assertThat(api.put("/api/v1/players/" + cleo.userId() + "/follow", null, ada.accessToken()).text("relation"))
                .isEqualTo("REQUESTED");
        assertThat(api.delete("/api/v1/players/" + ben.userId() + "/follower", cleo.accessToken()).status())
                .isEqualTo(204);
        assertThat(page(ben, cleo).get("relation").asString()).isEqualTo("NONE");

        // An account that becomes public lets in whoever was waiting.
        api.put("/api/v1/social/settings", Map.of("privateAccount", false), cleo.accessToken());
        assertThat(page(ada, cleo).get("relation").asString()).isEqualTo("FOLLOWING");
        assertThat(api.get("/api/v1/social/follow-requests", cleo.accessToken()).body()).isEmpty();

        // Taking a follow back.
        Reply unfollowed = api.delete("/api/v1/players/" + cleo.userId() + "/follow", ada.accessToken());
        assertThat(unfollowed.text("relation")).isEqualTo("NONE");
        assertThat(unfollowed.body().get("followers").asInt()).isZero();
        assertThat(cleoName).isNotEqualTo(adaName);
    }

    @Test
    void aMilestonePostsItselfAndASessionOnlyWhenItsPlayerSharesIt() {
        follow(ben, ada);

        // Enough for a few levels at once: the first round level is crossed, and that posts.
        String first = finish(
                ada,
                minutesAgo(90),
                "Push day",
                sets("bench-press", 6, 8, 60),
                sets("overhead-press", 6, 8, 30),
                sets("back-squat", 6, 8, 80),
                sets("barbell-row", 6, 8, 50));
        await(() -> !posts(ben, "LEVEL").isEmpty());
        JsonNode level = posts(ben, "LEVEL").getFirst();
        assertThat(level.get("headline").asString()).startsWith("Reached level ");
        assertThat(level.get("level").asInt()).isGreaterThanOrEqualTo(5);
        assertThat(level.get("rankId").asString()).isEqualTo("novice");
        assertThat(level.get("author").get("username").asString()).isEqualTo(adaName);
        assertThat(level.get("author").get("level").asInt()).isGreaterThanOrEqualTo(level.get("level").asInt());
        assertThat(level.get("mine").asBoolean()).isFalse();
        // The session itself is not on the feed. Nobody asked for that.
        assertThat(posts(ben, "WORKOUT")).isEmpty();
        assertThat(api.get("/api/v1/feed/workouts/" + first, ada.accessToken()).body().has("postId"))
                .isFalse();

        // A workout that beats the one before posts its records, a line each.
        String second = finish(ada, minutesAgo(30), null, sets("bench-press", 1, 8, 70), sets("back-squat", 1, 8, 80));
        await(() -> !posts(ben, "RECORD").isEmpty());
        JsonNode record = posts(ben, "RECORD").getFirst();
        assertThat(record.get("headline").asString()).isEqualTo("Set 2 personal records");
        assertThat(record.get("lines")).hasSize(2);
        assertThat(record.get("lines").get(0).asString()).isEqualTo("Bench Press: 70 kg for 8 reps, up from 60 kg");
        assertThat(record.get("lines").get(1).asString())
                .startsWith("Bench Press: an estimated 88.")
                .endsWith(" kg for one rep, up from 76 kg");

        // Shared, a session is a post that says what it was.
        assertThat(api.put("/api/v1/feed/workouts/" + first, null, ben.accessToken()).code())
                .isEqualTo("workout_not_found");
        Reply shared = api.put("/api/v1/feed/workouts/" + first, null, ada.accessToken());
        assertThat(shared.status()).isEqualTo(200);
        String postId = shared.text("postId");
        assertThat(api.put("/api/v1/feed/workouts/" + first, null, ada.accessToken()).text("postId"))
                .isEqualTo(postId);
        assertThat(api.get("/api/v1/feed/workouts/" + first, ada.accessToken()).text("postId"))
                .isEqualTo(postId);
        JsonNode workout = posts(ben, "WORKOUT").getFirst();
        assertThat(workout.get("id").asString()).isEqualTo(postId);
        assertThat(workout.get("headline").asString()).isEqualTo("Finished Push day");
        assertThat(workout.get("lines"))
                .extracting(JsonNode::asString)
                .containsExactly(
                        "50 min, 24 sets, 10,560 kg lifted",
                        "Bench Press, 6 sets",
                        "Overhead Press, 6 sets",
                        "Back Squat, 6 sets",
                        "Barbell Row, 6 sets");
        // The same in numbers, for the app to lay out.
        JsonNode done = workout.get("workout");
        assertThat(done.get("minutes").asInt()).isEqualTo(50);
        assertThat(done.get("sets").asInt()).isEqualTo(24);
        assertThat(done.get("volumeKg").asLong()).isEqualTo(10_560);
        assertThat(done.get("moreExercises").asInt()).isZero();
        assertThat(done.get("exercises"))
                .extracting(exercise -> exercise.get("name").asString() + " " + exercise.get("sets").asInt())
                .containsExactly("Bench Press 6", "Overhead Press 6", "Back Squat 6", "Barbell Row 6");
        assertThat(level.has("workout")).isFalse();
        // Whoever reads a post sees its author the way they want to be shown.
        assertThat(workout.get("author").get("face").has("avatar")).isFalse();
        assertThat(api.patch("/api/v1/me", Map.of("avatar", "owl"), ada.accessToken()).status())
                .isEqualTo(200);
        assertThat(posts(ben, "WORKOUT").getFirst().get("author").get("face").get("avatar").asString())
                .isEqualTo("owl");
        // Only its owner is told which session it is.
        assertThat(workout.has("workoutId")).isFalse();
        assertThat(posts(ada, "WORKOUT").getFirst().get("workoutId").asString()).isEqualTo(first);
        assertThat(posts(ada, "WORKOUT").getFirst().get("mine").asBoolean()).isTrue();
        // The same posts are on the player's own page.
        assertThat(api.get("/api/v1/players/" + ada.userId() + "/posts", ben.accessToken())
                        .body()
                        .get("posts"))
                .extracting(post -> post.get("id").asString())
                .contains(postId);

        // Somebody who does not follow sees none of it on their feed.
        SignedIn stranger = api.register(newEmail());
        assertThat(feed(stranger).get("posts")).isEmpty();
        // A public account's post can still be opened.
        assertThat(api.get("/api/v1/feed/posts/" + postId, stranger.accessToken()).status())
                .isEqualTo(200);

        // The owner takes a post off, and can put a session back.
        assertThat(api.delete("/api/v1/feed/posts/" + postId, ben.accessToken()).code())
                .isEqualTo("post_not_found");
        assertThat(api.delete("/api/v1/feed/posts/" + postId, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(posts(ben, "WORKOUT")).isEmpty();
        assertThat(api.get("/api/v1/feed/posts/" + postId, ben.accessToken()).code())
                .isEqualTo("post_not_found");
        assertThat(api.get("/api/v1/feed/workouts/" + first, ada.accessToken()).body().has("postId"))
                .isFalse();
        assertThat(api.put("/api/v1/feed/workouts/" + first, null, ada.accessToken()).text("postId"))
                .isEqualTo(postId);
        assertThat(posts(ben, "WORKOUT")).hasSize(1);

        // A deleted workout takes what rests on it off the feed: the shared session and the records.
        assertThat(api.delete("/api/v1/workouts/" + second, ada.accessToken()).status())
                .isEqualTo(204);
        await(() -> posts(ben, "RECORD").isEmpty());
        assertThat(posts(ben, "WORKOUT")).hasSize(1);
        assertThat(api.delete("/api/v1/workouts/" + first, ada.accessToken()).status())
                .isEqualTo(204);
        await(() -> posts(ben, "WORKOUT").isEmpty());
        assertThat(api.put("/api/v1/feed/workouts/" + first, null, ada.accessToken()).code())
                .isEqualTo("workout_not_found");
    }

    @Test
    void whatPostsItselfIsARankARoundLevelAndARewardEarnedOnce() {
        follow(ben, ada);
        UUID user = UUID.fromString(ada.userId());

        // A level that is neither round nor a new rank says nothing.
        posting.levelReached(new LevelReached(user, 6, 7, 2600, "novice", "Novice", false));
        assertThat(posts(ben, "LEVEL")).isEmpty();
        // A round one does, also when it was jumped over, and twice is once.
        posting.levelReached(new LevelReached(user, 13, 16, 9000, "bronze", "Bronze", false));
        posting.levelReached(new LevelReached(user, 13, 16, 9000, "bronze", "Bronze", false));
        assertThat(posts(ben, "LEVEL")).hasSize(1);
        assertThat(posts(ben, "LEVEL").getFirst().get("headline").asString()).isEqualTo("Reached level 16");
        // A rank is named.
        posting.levelReached(new LevelReached(user, 19, 20, 14000, "iron", "Iron", true));
        JsonNode rank = posts(ben, "LEVEL").stream()
                .filter(post -> post.get("headline").asString().equals("Reached the rank Iron at level 20"))
                .findFirst()
                .orElseThrow();
        assertThat(rank.get("level").asInt()).isEqualTo(20);
        assertThat(rank.get("rankId").asString()).isEqualTo("iron");

        // A quest of the day comes round again and is not posted. A badge's tier and a quest done once are.
        Instant now = Instant.now();
        posting.rewardEarned(new RewardEarned(Ids.newId(), RewardKind.QUEST, user, "Five sets of eight", 150, null, now, false));
        assertThat(posts(ben, "REWARD")).isEmpty();
        UUID badge = Ids.newId();
        posting.rewardEarned(new RewardEarned(badge, RewardKind.BADGE, user, "Iron Will, tier 2", 500, null, now, true));
        posting.rewardEarned(new RewardEarned(Ids.newId(), RewardKind.QUEST, user, "First steps", 300, null, now, true));
        assertThat(posts(ben, "REWARD"))
                .extracting(post -> post.get("headline").asString())
                .containsExactlyInAnyOrder("Completed the quest First steps", "Earned the badge Iron Will, tier 2");
        assertThat(posts(ben, "REWARD"))
                .filteredOn(post -> post.get("headline").asString().startsWith("Earned"))
                .extracting(post -> post.get("xp").asInt())
                .containsExactly(500);

        // A reward that is withdrawn goes, and one whose withdrawal is heard of first never shows.
        posting.withhold(badge, user, Withheld.Reason.WITHDRAWN);
        assertThat(posts(ben, "REWARD")).hasSize(1);
        UUID gone = Ids.newId();
        posting.withhold(gone, user, Withheld.Reason.WITHDRAWN);
        posting.rewardEarned(new RewardEarned(gone, RewardKind.BADGE, user, "Early Bird, tier 1", 100, null, now, true));
        assertThat(posts(ben, "REWARD")).hasSize(1);

        // A workout whose XP a reviewer took back hides what rests on it until that is lifted.
        UUID workout = Ids.newId();
        posting.recordsBroken(new com.heroweight.records.RecordsBroken(
                workout, user, now, List.of("Deadlift: 200 kg for 1 rep, up from 190 kg")));
        assertThat(posts(ben, "RECORD")).hasSize(1);
        assertThat(posts(ben, "RECORD").getFirst().get("headline").asString()).isEqualTo("Set a personal record");
        posting.withhold(workout, user, Withheld.Reason.REVOKED);
        assertThat(posts(ben, "RECORD")).isEmpty();
        posting.release(workout);
        assertThat(posts(ben, "RECORD")).hasSize(1);
        // Deleted is for good.
        posting.withhold(workout, user, Withheld.Reason.REVOKED);
        posting.withhold(workout, user, Withheld.Reason.DELETED);
        posting.release(workout);
        assertThat(posts(ben, "RECORD")).isEmpty();

        // A place on a leaderboard names the board, and the submission whose video can be watched.
        UUID submission = Ids.newId();
        posting.leaderboardEntered(new com.heroweight.records.LeaderboardEntered(
                submission, user, Ids.newId(), "deadlift", "Deadlift", "200 kg", now));
        JsonNode place = posts(ben, "LEADERBOARD").getFirst();
        assertThat(place.get("headline").asString()).isEqualTo("On the Deadlift leaderboard with 200 kg");
        assertThat(place.get("boardId").asString()).isEqualTo("deadlift");
        assertThat(place.get("submissionId").asString()).isEqualTo(submission.toString());
    }

    @Test
    void aFeedIsReadAStretchAtATime() {
        follow(ben, ada);
        UUID user = UUID.fromString(ada.userId());
        for (int i = 0; i < 23; i++) {
            posting.rewardEarned(new RewardEarned(
                    Ids.newId(), RewardKind.BADGE, user, "Badge " + i, 10, null, Instant.now(), true));
        }

        JsonNode first = feed(ben);
        assertThat(first.get("posts")).hasSize(20);
        Reply rest = api.get("/api/v1/feed?before=" + first.get("next").asString(), ben.accessToken());
        assertThat(rest.body().get("posts")).hasSize(3);
        assertThat(rest.body().has("next")).isFalse();
        // Every post once, the newest first.
        List<String> ids = new ArrayList<>();
        first.get("posts").forEach(post -> ids.add(post.get("id").asString()));
        rest.body().get("posts").forEach(post -> ids.add(post.get("id").asString()));
        assertThat(ids).doesNotHaveDuplicates().isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @Test
    void aPostIsReactedToAndCommentedOnByThoseWhoCanReadIt() {
        follow(ben, ada);
        String post = post(ada, "Granite, tier 1");

        // One reaction per player, which can be changed and taken back.
        Reply reacted = api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "FIRE"), ben.accessToken());
        assertThat(reacted.status()).isEqualTo(200);
        assertThat(reacted.text("myReaction")).isEqualTo("FIRE");
        api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "STRONG"), ada.accessToken());
        Reply changed = api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "STRONG"), ben.accessToken());
        assertThat(changed.text("myReaction")).isEqualTo("STRONG");
        assertThat(changed.body().get("reactions")).hasSize(1);
        assertThat(changed.body().get("reactions").get(0).get("kind").asString()).isEqualTo("STRONG");
        assertThat(changed.body().get("reactions").get(0).get("count").asInt()).isEqualTo(2);
        Reply taken = api.delete("/api/v1/feed/posts/" + post + "/reaction", ben.accessToken());
        assertThat(taken.body().has("myReaction")).isFalse();
        assertThat(taken.body().get("reactions").get(0).get("count").asInt()).isEqualTo(1);
        assertThat(api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "CLAP"), ben.accessToken())
                        .status())
                .isEqualTo(400);

        // A comment is named by the phone, so sending it twice writes it once.
        String comment = Ids.newId().toString();
        Reply written = api.put(
                "/api/v1/feed/posts/" + post + "/comments/" + comment, Map.of("text", "  Well earned.  "), ben.accessToken());
        assertThat(written.status()).isEqualTo(200);
        assertThat(written.text("text")).isEqualTo("Well earned.");
        assertThat(written.body().get("author").get("username").asString()).isEqualTo(benName);
        assertThat(written.body().get("removable").asBoolean()).isTrue();
        assertThat(api.put(
                                "/api/v1/feed/posts/" + post + "/comments/" + comment,
                                Map.of("text", "Something else."),
                                ben.accessToken())
                        .text("text"))
                .isEqualTo("Well earned.");
        assertThat(api.put(
                                "/api/v1/feed/posts/" + post + "/comments/" + comment,
                                Map.of("text", "Mine now."),
                                ada.accessToken())
                        .code())
                .isEqualTo("comment_mismatch");
        assertThat(api.put(
                                "/api/v1/feed/posts/" + post + "/comments/" + Ids.newId(),
                                Map.of("text", "x".repeat(501)),
                                ben.accessToken())
                        .status())
                .isEqualTo(400);
        // A word nobody may post, however it is dressed up, and nothing is written.
        Reply slur = api.put(
                "/api/v1/feed/posts/" + post + "/comments/" + Ids.newId(),
                Map.of("text", "Lift more, you R3TARD."),
                ben.accessToken());
        assertThat(slur.status()).isEqualTo(400);
        assertThat(slur.code()).isEqualTo("wording_refused");
        String answer = Ids.newId().toString();
        api.put("/api/v1/feed/posts/" + post + "/comments/" + answer, Map.of("text", "Thanks!"), ada.accessToken());

        JsonNode comments = comments(ben, post);
        assertThat(comments).extracting(one -> one.get("text").asString()).containsExactly("Well earned.", "Thanks!");
        // Ben can remove his own. Ada, whose post it is, can remove either.
        assertThat(comments.get(0).get("removable").asBoolean()).isTrue();
        assertThat(comments.get(1).get("removable").asBoolean()).isFalse();
        assertThat(api.get("/api/v1/feed/posts/" + post, ben.accessToken()).body().get("comments").asInt())
                .isEqualTo(2);
        assertThat(api.delete("/api/v1/feed/posts/" + post + "/comments/" + answer, ben.accessToken()).code())
                .isEqualTo("comment_not_found");
        assertThat(api.delete("/api/v1/feed/posts/" + post + "/comments/" + comment, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(comments(ben, post))
                .extracting(one -> one.get("text").asString())
                .containsExactly("Thanks!");

        // Once the account is private, somebody who does not follow it reads and writes nothing.
        SignedIn stranger = api.register(newEmail());
        assertThat(api.get("/api/v1/feed/posts/" + post, stranger.accessToken()).status())
                .isEqualTo(200);
        api.put("/api/v1/social/settings", Map.of("privateAccount", true), ada.accessToken());
        assertThat(api.get("/api/v1/feed/posts/" + post, stranger.accessToken()).code())
                .isEqualTo("post_not_found");
        assertThat(api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "FIRE"), stranger.accessToken())
                        .code())
                .isEqualTo("post_not_found");
        assertThat(api.put(
                                "/api/v1/feed/posts/" + post + "/comments/" + Ids.newId(),
                                Map.of("text", "Hello"),
                                stranger.accessToken())
                        .code())
                .isEqualTo("post_not_found");
        // Whoever followed before keeps following.
        assertThat(api.get("/api/v1/feed/posts/" + post, ben.accessToken()).status())
                .isEqualTo(200);
    }

    @Test
    void aBlockCutsTwoPlayersOffFromEachOther() {
        follow(ben, ada);
        follow(ada, ben);
        String post = post(ada, "Granite, tier 1");
        String comment = Ids.newId().toString();
        api.put("/api/v1/feed/posts/" + post + "/comments/" + comment, Map.of("text", "Nice."), ben.accessToken());
        SignedIn cleo = api.register(newEmail());
        follow(cleo, ada);
        assertThat(comments(cleo, post)).hasSize(1);

        assertThat(api.put("/api/v1/players/" + ada.userId() + "/block", null, ada.accessToken()).code())
                .isEqualTo("cannot_block_self");
        assertThat(api.put("/api/v1/players/" + ben.userId() + "/block", null, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.put("/api/v1/players/" + ben.userId() + "/block", null, ada.accessToken()).status())
                .isEqualTo(204);

        // To the one who is blocked, the other is not there.
        assertThat(api.get("/api/v1/players/" + ada.userId(), ben.accessToken()).code())
                .isEqualTo("player_not_found");
        assertThat(api.put("/api/v1/players/" + ada.userId() + "/follow", null, ben.accessToken()).code())
                .isEqualTo("player_not_found");
        assertThat(names(api.get("/api/v1/players?username=" + adaName, ben.accessToken()))).isEmpty();
        assertThat(feed(ben).get("posts")).isEmpty();
        assertThat(api.get("/api/v1/feed/posts/" + post, ben.accessToken()).code())
                .isEqualTo("post_not_found");
        // The one who blocked sees that they did, and nothing else of the other.
        JsonNode benSeenByAda = page(ada, ben);
        assertThat(benSeenByAda.get("blocked").asBoolean()).isTrue();
        assertThat(benSeenByAda.get("relation").asString()).isEqualTo("NONE");
        assertThat(benSeenByAda.get("followsMe").asBoolean()).isFalse();
        assertThat(benSeenByAda.get("visible").asBoolean()).isFalse();
        assertThat(names(api.get("/api/v1/social/blocks", ada.accessToken()))).containsExactly(benName);
        assertThat(names(api.get("/api/v1/players/" + ada.userId() + "/followers", ada.accessToken())))
                .doesNotContain(benName);
        // Ben's comment is hidden from Ada, and still there for everybody else.
        assertThat(comments(ada, post)).isEmpty();
        assertThat(comments(cleo, post)).hasSize(1);

        // Ending the block does not bring the follows back.
        assertThat(api.delete("/api/v1/players/" + ben.userId() + "/block", ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(page(ben, ada).get("relation").asString()).isEqualTo("NONE");
        assertThat(api.get("/api/v1/social/blocks", ada.accessToken()).body()).isEmpty();
    }

    @Test
    void aReportWaitsForAReviewerAndUpheldRemovesWhatWasReported() {
        SignedIn reviewer = reviewer();
        follow(ben, ada);
        String post = post(ada, "Granite, tier 1");
        String comment = Ids.newId().toString();
        api.put("/api/v1/feed/posts/" + post + "/comments/" + comment, Map.of("text", "Buy followers at example.com"), ben.accessToken());

        // Ada reports the comment under her post. Twice is once.
        String report = Ids.newId().toString();
        Map<String, Object> aboutComment =
                Map.of("subject", "COMMENT", "subjectId", comment, "reason", "SPAM", "note", "An advert.");
        assertThat(api.put("/api/v1/social/reports/" + report, aboutComment, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.put("/api/v1/social/reports/" + report, aboutComment, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.put("/api/v1/social/reports/" + Ids.newId(), aboutComment, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(count("social_report where subject_id = ?::uuid", comment)).isEqualTo(1);
        assertThat(api.put("/api/v1/social/reports/" + Ids.newId(), aboutComment, ben.accessToken()).code())
                .isEqualTo("cannot_report_self");
        assertThat(api.put(
                                "/api/v1/social/reports/" + Ids.newId(),
                                Map.of("subject", "COMMENT", "subjectId", Ids.newId().toString(), "reason", "SPAM"),
                                ada.accessToken())
                        .code())
                .isEqualTo("comment_not_found");

        // The reviewer reads what it is in sentences.
        await(() -> review(reviewer, comment) != null);
        JsonNode review = review(reviewer, comment);
        assertThat(review.get("kind").asString()).isEqualTo("REPORT");
        assertThat(review.get("userId").asString()).isEqualTo(ben.userId());
        assertThat(review.get("username").asString()).isEqualTo(benName);
        assertThat(review.get("summary").asString()).isEqualTo("A comment was reported: spam.");
        assertThat(review.get("notes"))
                .extracting(JsonNode::asString)
                .containsExactly(
                        "The comment says: \"Buy followers at example.com\"",
                        "It was written under the post \"Earned the badge Granite, tier 1\"",
                        "Reported by %s.".formatted(adaName),
                        "They wrote: \"An advert.\"",
                        "Upholding the report removes the comment.");

        // Upheld, the comment is gone.
        decide(reviewer, review, true);
        await(() -> comments(ada, post).isEmpty());
        assertThat(jdbc.queryForObject("select status from social_report where id = ?::uuid", String.class, report))
                .isEqualTo("UPHELD");
        // Ada hears that her report was agreed with, once, though she sent it under two ids.
        await(() -> !told(ada, "report").isEmpty());
        assertThat(told(ada, "report"))
                .extracting(one -> one.get("text").asString())
                .containsExactly("A reviewer agreed with your report of a comment. It was removed.");
        assertThat(told(ada, "report").getFirst().get("target").asString()).isEqualTo("NONE");
        // Ben hears that his comment is gone, with what it said, and is led to the post it was under.
        await(() -> !told(ben, "removed your comment").isEmpty());
        JsonNode removed = told(ben, "removed your comment").getFirst();
        assertThat(removed.get("text").asString())
                .isEqualTo("A reviewer removed your comment \"Buy followers at example.com\" after it was reported.");
        assertThat(removed.get("kind").asString()).isEqualTo("REVIEW");
        assertThat(removed.get("target").asString()).isEqualTo("POST");
        assertThat(removed.get("targetId").asString()).isEqualTo(post);

        // Ben reports the post. Dismissed, it stays.
        String second = Ids.newId().toString();
        assertThat(api.put(
                                "/api/v1/social/reports/" + second,
                                Map.of("subject", "POST", "subjectId", post, "reason", "CHEATING"),
                                ben.accessToken())
                        .status())
                .isEqualTo(204);
        await(() -> review(reviewer, post) != null);
        assertThat(review(reviewer, post).get("summary").asString()).isEqualTo("A post was reported: cheating.");
        decide(reviewer, review(reviewer, post), false);
        await(() -> "DISMISSED"
                .equals(jdbc.queryForObject("select status from social_report where id = ?::uuid", String.class, second)));
        assertThat(api.get("/api/v1/feed/posts/" + post, ben.accessToken()).status())
                .isEqualTo(200);
        // Ben hears that too. Ada, whose post stays, hears nothing of it.
        await(() -> !told(ben, "your report").isEmpty());
        assertThat(told(ben, "your report"))
                .extracting(one -> one.get("text").asString())
                .containsExactly("A reviewer looked at your report of a post and left things as they are.");
        assertThat(told(ada, "your post")).isEmpty();

        // A player is reported with a review of their own each time; upholding it removes nothing.
        String third = Ids.newId().toString();
        assertThat(api.put(
                                "/api/v1/social/reports/" + third,
                                Map.of("subject", "PLAYER", "subjectId", ben.userId(), "reason", "HARASSMENT"),
                                ada.accessToken())
                        .status())
                .isEqualTo(204);
        await(() -> review(reviewer, third) != null);
        assertThat(review(reviewer, third).get("summary").asString()).isEqualTo("A player was reported: harassment.");
        decide(reviewer, review(reviewer, third), true);
        await(() -> "UPHELD"
                .equals(jdbc.queryForObject("select status from social_report where id = ?::uuid", String.class, third)));
        assertThat(api.get("/api/v1/players/" + ben.userId(), ada.accessToken()).status())
                .isEqualTo(200);
        await(() -> told(ada, "report").size() == 2);
        assertThat(told(ada, "report"))
                .extracting(one -> one.get("text").asString())
                .contains("A reviewer agreed with your report of a player.");

        // A post that is taken off the feed over a report tells its owner, with what it said.
        String marble = post(ada, "Marble, tier 1");
        api.put(
                "/api/v1/social/reports/" + Ids.newId(),
                Map.of("subject", "POST", "subjectId", marble, "reason", "INAPPROPRIATE"),
                ben.accessToken());
        await(() -> review(reviewer, marble) != null);
        decide(reviewer, review(reviewer, marble), true);
        await(() -> !told(ada, "your post").isEmpty());
        JsonNode taken = told(ada, "your post").getFirst();
        assertThat(taken.get("text").asString())
                .isEqualTo("A reviewer took your post \"Earned the badge Marble, tier 1\" off the feed after it was reported.");
        assertThat(taken.get("target").asString()).isEqualTo("NONE");
        assertThat(taken.has("targetId")).isFalse();
        assertThat(api.get("/api/v1/feed/posts/" + marble, ben.accessToken()).code())
                .isEqualTo("post_not_found");

        // A report of a post its owner takes off leaves the queue undecided.
        String other = post(ada, "Granite, tier 2");
        String fourth = Ids.newId().toString();
        api.put(
                "/api/v1/social/reports/" + fourth,
                Map.of("subject", "POST", "subjectId", other, "reason", "OTHER"),
                ben.accessToken());
        await(() -> review(reviewer, other) != null);
        api.delete("/api/v1/feed/posts/" + other, ada.accessToken());
        await(() -> review(reviewer, other) == null);
        assertThat(jdbc.queryForObject("select status from social_report where id = ?::uuid", String.class, fourth))
                .isEqualTo("CLOSED");
        // Nobody decided anything, so nobody is told anything: Ben has his two answers and no third.
        assertThat(told(ben, "your report")).hasSize(2);
    }

    @Test
    void theCommentsOfAPostAreReadAStretchAtATime() {
        follow(ben, ada);
        String post = post(ada, "Granite, tier 1");
        // 53 comments, more than one player may write in an hour.
        List<String> written = new ArrayList<>();
        for (int i = 0; i < 53; i++) {
            SignedIn writer = i % 2 == 0 ? ada : ben;
            String text = "Comment " + i;
            assertThat(api.put(
                                    "/api/v1/feed/posts/" + post + "/comments/" + Ids.newId(),
                                    Map.of("text", text),
                                    writer.accessToken())
                            .status())
                    .isEqualTo(200);
            written.add(text);
        }

        // The latest fifty, the oldest of them first, and where to go on from.
        Reply latest = api.get("/api/v1/feed/posts/" + post + "/comments", ben.accessToken());
        assertThat(latest.status()).isEqualTo(200);
        assertThat(latest.body().get("comments"))
                .extracting(one -> one.get("text").asString())
                .containsExactlyElementsOf(written.subList(3, 53));
        String earlier = latest.text("earlier");
        assertThat(earlier).isEqualTo(latest.body().get("comments").get(0).get("id").asString());

        // The three before them, and that is the beginning.
        Reply first = api.get("/api/v1/feed/posts/" + post + "/comments?before=" + earlier, ben.accessToken());
        assertThat(first.body().get("comments"))
                .extracting(one -> one.get("text").asString())
                .containsExactlyElementsOf(written.subList(0, 3));
        assertThat(first.body().has("earlier")).isFalse();
        assertThat(api.get("/api/v1/feed/posts/" + post, ben.accessToken()).body().get("comments").asInt())
                .isEqualTo(53);

        // A comment that was removed meanwhile still says where the reader was.
        assertThat(api.delete("/api/v1/feed/posts/" + post + "/comments/" + earlier, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.get("/api/v1/feed/posts/" + post + "/comments?before=" + earlier, ben.accessToken())
                        .body()
                        .get("comments"))
                .hasSize(3);
        // A comment of another post does not.
        String other = post(ada, "Granite, tier 2");
        String elsewhere = Ids.newId().toString();
        api.put("/api/v1/feed/posts/" + other + "/comments/" + elsewhere, Map.of("text", "Hello"), ben.accessToken());
        assertThat(api.get("/api/v1/feed/posts/" + post + "/comments?before=" + elsewhere, ben.accessToken())
                        .code())
                .isEqualTo("comment_not_found");
    }

    @Test
    void aPlayerCanSwitchOffThePostsTheirMilestonesMake() {
        follow(ben, ada);
        Reply settings = api.get("/api/v1/social/settings", ada.accessToken());
        assertThat(settings.body().get("postsMilestones").asBoolean()).isTrue();
        String before = post(ada, "Granite, tier 1");

        // Off: nothing posts itself from now on. What was on the feed stays.
        Reply off = api.put(
                "/api/v1/social/settings", Map.of("privateAccount", false, "postsMilestones", false), ada.accessToken());
        assertThat(off.status()).isEqualTo(200);
        assertThat(off.body().get("postsMilestones").asBoolean()).isFalse();
        assertThat(off.body().get("privateAccount").asBoolean()).isFalse();
        UUID user = UUID.fromString(ada.userId());
        UUID missed = Ids.newId();
        posting.rewardEarned(new RewardEarned(missed, RewardKind.BADGE, user, "Granite, tier 2", 100, null, Instant.now(), true));
        posting.levelReached(new LevelReached(user, 19, 20, 14000, "iron", "Iron", true));
        assertThat(feed(ben).get("posts")).extracting(post -> post.get("id").asString()).containsExactly(before);

        // A session is shared by hand, and still can be.
        String session = finish(ada, minutesAgo(5), "Leg day", sets("back-squat", 3, 5, 100));
        assertThat(api.put("/api/v1/feed/workouts/" + session, null, ada.accessToken()).status())
                .isEqualTo(200);
        assertThat(posts(ben, "WORKOUT")).hasSize(1);

        // A request that leaves the switch out leaves it as it is.
        Reply untouched = api.put("/api/v1/social/settings", Map.of("privateAccount", false), ada.accessToken());
        assertThat(untouched.body().get("postsMilestones").asBoolean()).isFalse();

        // On again: what is reached now is posted, what was reached meanwhile is not posted afterwards.
        api.put("/api/v1/social/settings", Map.of("privateAccount", false, "postsMilestones", true), ada.accessToken());
        posting.rewardEarned(new RewardEarned(missed, RewardKind.BADGE, user, "Granite, tier 2", 100, null, Instant.now(), true));
        posting.rewardEarned(new RewardEarned(Ids.newId(), RewardKind.BADGE, user, "Granite, tier 3", 100, null, Instant.now(), true));
        assertThat(posts(ben, "REWARD"))
                .extracting(post -> post.get("headline").asString())
                .contains("Earned the badge Granite, tier 3", "Earned the badge Granite, tier 1");
    }

    @Test
    void aProfileShowsTheGameToEverybodyAlsoOfAPrivateAccount() {
        assertThat(api.put("/api/v1/social/settings", Map.of("privateAccount", true), ada.accessToken())
                        .status())
                .isEqualTo(200);
        finish(
                ada,
                minutesAgo(30),
                "Push day",
                sets("bench-press", 4, 8, 60),
                sets("overhead-press", 4, 8, 30),
                sets("back-squat", 4, 8, 80),
                sets("barbell-row", 4, 8, 50));
        await(() -> progressOf(ada, ada).get("records").size() == 3
                && progressOf(ada, ada).get("level").asInt() > 1);

        // A stranger sees the levels, the badges and the latest records, though not the posts.
        assertThat(api.get("/api/v1/players/" + ada.userId() + "/posts", ben.accessToken()).code())
                .isEqualTo("account_private");
        JsonNode seen = progressOf(ben, ada);
        assertThat(seen.get("level").asInt()).isEqualTo(page(ben, ada).get("level").asInt());
        assertThat(seen.get("totalXp").asLong()).isPositive();
        assertThat(seen.get("rank").get("id").asString()).isEqualTo("novice");
        assertThat(seen.get("skills")).hasSize(4);
        assertThat(seen.get("totalLevel").asInt()).isGreaterThan(4);
        assertThat(seen.get("streakWeeks").asInt()).isNotNegative();
        assertThat(seen.get("badges")).isNotEmpty();
        JsonNode workouts = null;
        for (JsonNode badge : seen.get("badges")) {
            if (badge.get("metric").asString().equals("WORKOUTS")) {
                workouts = badge;
            }
        }
        assertThat(workouts).isNotNull();
        assertThat(workouts.get("progress").asInt()).isEqualTo(1);
        // Three exercises at most, the latest first, each with its best sets.
        assertThat(seen.get("records")).hasSize(3);
        assertThat(seen.get("records").get(0).get("records")).isNotEmpty();
        // What is held, what a tier pays and what the player weighs are theirs alone.
        assertThat(seen.has("heldXp")).isFalse();
        assertThat(seen.get("badges").get(0).has("xp")).isFalse();
        assertThat(seen.get("records").get(0).get("records").get(0).has("timesBodyweight"))
                .isFalse();

        // A block hides it both ways: the blocked find nobody, the one who blocked sees nothing.
        SignedIn cleo = api.register(newEmail());
        assertThat(api.put("/api/v1/players/" + cleo.userId() + "/block", null, ada.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.get("/api/v1/players/" + ada.userId() + "/progress", cleo.accessToken()).code())
                .isEqualTo("player_not_found");
        assertThat(api.get("/api/v1/players/" + cleo.userId() + "/progress", ada.accessToken()).code())
                .isEqualTo("account_private");
        assertThat(api.get("/api/v1/players/" + Ids.newId() + "/progress", ada.accessToken()).code())
                .isEqualTo("player_not_found");
    }

    @Test
    void aBannedPlayerIsShownToNobody() {
        SignedIn reviewer = reviewer();
        follow(ben, ada);
        String post = post(ada, "Granite, tier 1");
        assertThat(feed(ben).get("posts")).hasSize(1);

        assertThat(api.put(
                                "/api/v1/admin/sanctions/" + Ids.newId(),
                                Map.of("userId", ada.userId(), "kind", "BAN", "reason", "Made-up lifts."),
                                reviewer.accessToken())
                        .status())
                .isEqualTo(200);
        await(() -> api.get("/api/v1/players/" + ada.userId(), ben.accessToken()).status() == 404);
        assertThat(feed(ben).get("posts")).isEmpty();
        assertThat(api.get("/api/v1/feed/posts/" + post, ben.accessToken()).code())
                .isEqualTo("post_not_found");
        assertThat(names(api.get("/api/v1/players?username=" + adaName, ben.accessToken()))).isEmpty();
        assertThat(names(api.get("/api/v1/players/" + ben.userId() + "/following", ben.accessToken())))
                .isEmpty();
    }

    @Test
    void purgingAnAccountErasesWhatItDidAndWhatWasDoneToIt() {
        follow(ben, ada);
        follow(ada, ben);
        String post = post(ada, "Granite, tier 1");
        api.put("/api/v1/feed/posts/" + post + "/reaction", Map.of("kind", "FIRE"), ben.accessToken());
        api.put("/api/v1/feed/posts/" + post + "/comments/" + Ids.newId(), Map.of("text", "Nice."), ben.accessToken());
        String benPost = post(ben, "Granite, tier 1");
        api.put("/api/v1/feed/posts/" + benPost + "/reaction", Map.of("kind", "FIRE"), ada.accessToken());
        api.put("/api/v1/feed/posts/" + benPost + "/comments/" + Ids.newId(), Map.of("text", "Nice."), ada.accessToken());
        api.put("/api/v1/social/settings", Map.of("privateAccount", true), ada.accessToken());
        SignedIn cleo = api.register(newEmail());
        api.put("/api/v1/players/" + cleo.userId() + "/block", null, ada.accessToken());
        api.put(
                "/api/v1/social/reports/" + Ids.newId(),
                Map.of("subject", "PLAYER", "subjectId", ben.userId(), "reason", "OTHER"),
                ada.accessToken());

        assertThat(api.delete("/api/v1/me", ada.accessToken()).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", ada.userId());
        purger.purgeDue();

        await(() -> count("social_follow where follower_id = ?::uuid", ada.userId()) == 0
                && count("social_follow where followee_id = ?::uuid", ada.userId()) == 0
                && count("social_block where blocker_id = ?::uuid", ada.userId()) == 0
                && count("social_player where id = ?::uuid", ada.userId()) == 0
                && count("feed_post where user_id = ?::uuid", ada.userId()) == 0
                && count("feed_reaction where user_id = ?::uuid", ada.userId()) == 0
                && count("feed_comment where user_id = ?::uuid", ada.userId()) == 0
                && count("social_report where reporter_id = ?::uuid", ada.userId()) == 0);
        // What Ben did under her post went with the post. His own post is still there.
        assertThat(count("feed_reaction where post_id = ?::uuid", post)).isZero();
        assertThat(count("feed_comment where post_id = ?::uuid", post)).isZero();
        assertThat(api.get("/api/v1/feed/posts/" + benPost, ben.accessToken()).body().get("comments").asInt())
                .isZero();
    }

    private static Instant minutesAgo(int minutes) {
        return Instant.now().minus(Duration.ofMinutes(minutes));
    }

    /** The same set this many times, as the app sends it. */
    private List<Map<String, Object>> sets(String slug, int count, int reps, int weightKg) {
        List<Map<String, Object>> sets = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Map<String, Object> set = new HashMap<>();
            set.put("exerciseId", exercises.get(slug));
            set.put("reps", reps);
            set.put("weightKg", weightKg);
            sets.add(set);
        }
        return sets;
    }

    /**
     * Stores a workout of this player that ended at {@code finishedAt} and was logged as it
     * happened, its sets two minutes apart, and returns its id.
     */
    @SafeVarargs
    private String finish(SignedIn user, Instant finishedAt, String name, List<Map<String, Object>>... exercisesDone) {
        List<Map<String, Object>> all = new ArrayList<>();
        for (List<Map<String, Object>> sets : exercisesDone) {
            all.addAll(sets);
        }
        Instant startedAt = finishedAt.minus(Duration.ofMinutes(all.size() * 2L + 2));
        List<Map<String, Object>> timed = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            Map<String, Object> set = new HashMap<>(all.get(i));
            set.put("id", Ids.newId().toString());
            set.put("performedAt", startedAt.plusSeconds((i + 1) * 120L).toString());
            timed.add(set);
        }
        Map<String, Object> body = new HashMap<>();
        body.put("startedAt", startedAt.toString());
        body.put("finishedAt", finishedAt.toString());
        body.put("sets", timed);
        if (name != null) {
            body.put("name", name);
        }
        String id = Ids.newId().toString();
        Reply reply = api.put("/api/v1/workouts/" + id, body, user.accessToken());
        assertThat(reply.status()).isEqualTo(200);
        return id;
    }

    /** Gives the player a name to be listed under, and returns it. */
    private String named(SignedIn user) {
        String name = "lifter_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        assertThat(api.patch("/api/v1/me", Map.of("username", name), user.accessToken()).status())
                .isEqualTo(200);
        return name;
    }

    private void follow(SignedIn follower, SignedIn followee) {
        Reply followed = api.put("/api/v1/players/" + followee.userId() + "/follow", null, follower.accessToken());
        assertThat(followed.status()).isEqualTo(200);
        assertThat(followed.text("relation")).isEqualTo("FOLLOWING");
    }

    /** Puts a post on the player's feed, the way a badge's tier does, and returns its id. */
    private String post(SignedIn user, String badge) {
        UUID reward = Ids.newId();
        posting.rewardEarned(new RewardEarned(
                reward, RewardKind.BADGE, UUID.fromString(user.userId()), badge, 100, null, Instant.now(), true));
        return jdbc.queryForObject("select id from feed_post where subject_id = ?", String.class, reward);
    }

    /** The latest comments under a post as a reader sees them, the oldest first. */
    private JsonNode comments(SignedIn reader, String postId) {
        Reply comments = api.get("/api/v1/feed/posts/" + postId + "/comments", reader.accessToken());
        assertThat(comments.status()).isEqualTo(200);
        return comments.body().get("comments");
    }

    /** What a player was told that has these words in it. */
    private List<JsonNode> told(SignedIn user, String words) {
        Reply list = api.get("/api/v1/notifications", user.accessToken());
        assertThat(list.status()).isEqualTo(200);
        List<JsonNode> told = new ArrayList<>();
        for (JsonNode one : list.body().get("notifications")) {
            if (one.get("text").asString().contains(words)) {
                told.add(one);
            }
        }
        return told;
    }

    private JsonNode progressOf(SignedIn reader, SignedIn player) {
        Reply reply = api.get("/api/v1/players/" + player.userId() + "/progress", reader.accessToken());
        assertThat(reply.status()).isEqualTo(200);
        return reply.body();
    }

    private JsonNode page(SignedIn reader, SignedIn player) {
        Reply page = api.get("/api/v1/players/" + player.userId(), reader.accessToken());
        assertThat(page.status()).isEqualTo(200);
        return page.body();
    }

    private JsonNode feed(SignedIn reader) {
        Reply feed = api.get("/api/v1/feed", reader.accessToken());
        assertThat(feed.status()).isEqualTo(200);
        return feed.body();
    }

    /** The posts of one kind on a reader's feed, the newest first. */
    private List<JsonNode> posts(SignedIn reader, String kind) {
        List<JsonNode> posts = new ArrayList<>();
        for (JsonNode post : feed(reader).get("posts")) {
            if (post.get("kind").asString().equals(kind)) {
                posts.add(post);
            }
        }
        return posts;
    }

    private static List<String> names(Reply players) {
        assertThat(players.status()).isEqualTo(200);
        List<String> names = new ArrayList<>();
        // A player who has not picked a name is listed without one.
        players.body()
                .forEach(player -> names.add(player.has("username") ? player.get("username").asString() : "(nameless)"));
        return names;
    }

    /** The open review of this subject as a reviewer sees it, or null when there is none. */
    private JsonNode review(SignedIn reviewer, String subjectId) {
        Reply reviews = api.get("/api/v1/admin/reviews", reviewer.accessToken());
        assertThat(reviews.status()).isEqualTo(200);
        for (JsonNode review : reviews.body()) {
            if (review.get("subjectId").asString().equals(subjectId)) {
                return review;
            }
        }
        return null;
    }

    private void decide(SignedIn reviewer, JsonNode review, boolean approved) {
        assertThat(api.put(
                                "/api/v1/admin/reviews/" + review.get("id").asString() + "/decision",
                                Map.of("approved", approved),
                                reviewer.accessToken())
                        .status())
                .isEqualTo(204);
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

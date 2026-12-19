package com.heroweight.moderation;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.moderation.review.Reviews;
import com.heroweight.platform.Ids;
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
 * Sanctions from the outside: a reviewer takes back XP, leaves a player out of leaderboards or
 * bans an account, the player reads why and appeals once, and the appeal is answered in the review
 * queue. Held XP in the same queue is covered by the integrity tests.
 */
@ApiIntegrationTest
class ModerationApiTests {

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
    Reviews reviews;

    TestApi api;
    String email;
    SignedIn player;
    SignedIn reviewer;
    String benchPress;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        email = newEmail();
        player = api.register(email);
        reviewer = reviewer();
        for (JsonNode exercise : api.get("/api/v1/exercises", player.accessToken()).body()) {
            if (exercise.get("slug").asString().equals("bench-press")) {
                benchPress = exercise.get("id").asString();
            }
        }
    }

    @Test
    void xpAReviewerTakesBackIsGivenBackWhenTheAppealIsGranted() {
        String workout = finishWorkout();
        await(() -> totalXp() == 200);
        String sanctionId = Ids.newId().toString();
        Map<String, Object> reversal = Map.of(
                "userId", player.userId(),
                "kind", "XP_REVERSAL",
                "workoutId", workout,
                "reason", "The video of this session shows half the weight.");

        Reply imposed = api.put("/api/v1/admin/sanctions/" + sanctionId, reversal, reviewer.accessToken());
        assertThat(imposed.status()).isEqualTo(200);
        assertThat(imposed.text("id")).isEqualTo(sanctionId);
        assertThat(imposed.text("kind")).isEqualTo("XP_REVERSAL");
        assertThat(imposed.text("workoutId")).isEqualTo(workout);
        assertThat(imposed.body().has("liftedAt")).isFalse();
        assertThat(imposed.body().has("appeal")).isFalse();
        // The reviewer's phone names the sanction, so sending it again imposes nothing new.
        assertThat(api.put("/api/v1/admin/sanctions/" + sanctionId, reversal, reviewer.accessToken()).status())
                .isEqualTo(200);
        Reply again = api.put("/api/v1/admin/sanctions/" + Ids.newId(), reversal, reviewer.accessToken());
        assertThat(again.status()).isEqualTo(409);
        assertThat(again.code()).isEqualTo("already_sanctioned");

        // Integrity stops counting the workout, progression takes the XP back, trust goes down.
        await(() -> totalXp() == 0);
        assertThat(checkStatus(workout)).isEqualTo("REVOKED");
        assertThat(paid(workout)).isNull();
        assertThat(trust()).isEqualTo(50 - 25);

        // The player reads what was done and why, and appeals. There is one appeal.
        JsonNode mine = api.get("/api/v1/sanctions", player.accessToken()).body();
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).get("reason").asString()).isEqualTo("The video of this session shows half the weight.");
        String appealPath = "/api/v1/sanctions/" + sanctionId + "/appeal";
        Map<String, Object> words = Map.of("text", "  That was my warm-up. The working sets came after.  ");
        Reply appealed = api.put(appealPath, words, player.accessToken());
        assertThat(appealed.status()).isEqualTo(200);
        assertThat(appealed.body().get("appeal").get("status").asString()).isEqualTo("OPEN");
        assertThat(appealed.body().get("appeal").get("text").asString())
                .isEqualTo("That was my warm-up. The working sets came after.");
        assertThat(api.put(appealPath, words, player.accessToken()).status()).isEqualTo(200);
        Reply second = api.put(appealPath, Map.of("text", "And another thing."), player.accessToken());
        assertThat(second.status()).isEqualTo(409);
        assertThat(second.code()).isEqualTo("already_appealed");
        // Nobody appeals for somebody else.
        SignedIn other = api.register(newEmail());
        assertThat(api.put(appealPath, words, other.accessToken()).code()).isEqualTo("sanction_not_found");
        assertThat(api.get("/api/v1/sanctions", other.accessToken()).body()).isEmpty();

        // The appeal waits in the same queue as held XP.
        JsonNode review = review(sanctionId);
        assertThat(review.get("kind").asString()).isEqualTo("APPEAL");
        assertThat(review.get("userId").asString()).isEqualTo(player.userId());
        assertThat(review.get("summary").asString()).isEqualTo("Appeal against XP that was taken back.");
        assertThat(review.get("notes"))
                .extracting(JsonNode::asString)
                .containsExactly(
                        "The reason given: The video of this session shows half the weight.",
                        "The player writes: That was my warm-up. The working sets came after.");

        Reply granted = api.put(
                "/api/v1/admin/reviews/" + review.get("id").asString() + "/decision",
                Map.of("approved", true, "note", "Fair enough: the later sets are on the video too."),
                reviewer.accessToken());
        assertThat(granted.status()).isEqualTo(204);

        // Granting it lifts the sanction at once, and the XP follows.
        JsonNode lifted = api.get("/api/v1/sanctions", player.accessToken()).body().get(0);
        assertThat(lifted.has("liftedAt")).isTrue();
        assertThat(lifted.get("appeal").get("status").asString()).isEqualTo("GRANTED");
        assertThat(lifted.get("appeal").get("answer").asString())
                .isEqualTo("Fair enough: the later sets are on the video too.");
        assertThat(lifted.get("appeal").has("decidedAt")).isTrue();
        assertThat(review(sanctionId)).isNull();
        await(() -> totalXp() == 200);
        assertThat(checkStatus(workout)).isEqualTo("CLEAR");
        assertThat(paid(workout).get("xp").asLong()).isEqualTo(200);
        assertThat(trust()).isEqualTo(51);
        Reply tooLate = api.put(appealPath, Map.of("text", "Thanks."), player.accessToken());
        assertThat(tooLate.code()).isEqualTo("already_appealed");

        // If the player deletes the workout after all, what was given back goes too.
        assertThat(api.delete("/api/v1/workouts/" + workout, player.accessToken()).status()).isEqualTo(204);
        await(() -> totalXp() == 0);
        assertThat(paid(workout)).isNull();
    }

    @Test
    void aBannedAccountCanOnlyReadItsSanctionsAndAppeal() {
        String username = "banned_" + player.userId().substring(24);
        assertThat(api.patch("/api/v1/me", Map.of("username", username), player.accessToken()).status())
                .isEqualTo(200);
        String sanctionId = Ids.newId().toString();
        Map<String, Object> ban =
                Map.of("userId", player.userId(), "kind", "BAN", "reason", "Three made-up sessions in a week.");

        assertThat(api.put("/api/v1/admin/sanctions/" + sanctionId, ban, reviewer.accessToken()).status())
                .isEqualTo(200);
        Reply twice = api.put("/api/v1/admin/sanctions/" + Ids.newId(), ban, reviewer.accessToken());
        assertThat(twice.code()).isEqualTo("already_sanctioned");

        // The token the player already holds runs out within minutes. Every new one says "banned".
        Reply renewed = api.refresh(player.refreshToken());
        assertThat(renewed.body().get("user").get("banned").asBoolean()).isTrue();
        String banned = renewed.text("accessToken");
        Reply refused = api.get("/api/v1/progression", banned);
        assertThat(refused.status()).isEqualTo(403);
        assertThat(refused.code()).isEqualTo("account_banned");
        assertThat(refused.text("requestId")).isNotBlank();
        assertThat(api.get("/api/v1/exercises", banned).code()).isEqualTo("account_banned");
        assertThat(api.put("/api/v1/workouts/" + Ids.newId(), Map.of(), banned).code())
                .isEqualTo("account_banned");
        // Signing in again does not help.
        SignedIn again = api.login(email, TestApi.PASSWORD);
        assertThat(again.body().get("user").get("banned").asBoolean()).isTrue();
        assertThat(api.get("/api/v1/progression", again.accessToken()).code()).isEqualTo("account_banned");

        // Their own account and their sanctions still answer.
        assertThat(api.get("/api/v1/me", banned).body().get("banned").asBoolean()).isTrue();
        assertThat(api.get("/api/v1/me/sessions", banned).status()).isEqualTo(200);
        assertThat(api.get("/api/v1/meta", banned).status()).isEqualTo(200);
        JsonNode mine = api.get("/api/v1/sanctions", banned).body();
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).get("kind").asString()).isEqualTo("BAN");
        // A reviewer who looks the player up sees the ban.
        JsonNode found = api.get("/api/v1/admin/users?username=" + username.substring(0, 10), reviewer.accessToken())
                .body();
        assertThat(found).hasSize(1);
        assertThat(found.get(0).get("id").asString()).isEqualTo(player.userId());
        assertThat(found.get(0).get("banned").asBoolean()).isTrue();
        assertThat(found.get(0).has("email")).isFalse();

        // An appeal that is refused leaves the ban in place, with the reviewer's answer.
        Reply appealed = api.put(
                "/api/v1/sanctions/" + sanctionId + "/appeal", Map.of("text", "I was testing the app."), banned);
        assertThat(appealed.status()).isEqualTo(200);
        Reply answered = api.put(
                "/api/v1/admin/reviews/" + review(sanctionId).get("id").asString() + "/decision",
                Map.of("approved", false, "note", "The sessions were posted as real ones."),
                reviewer.accessToken());
        assertThat(answered.status()).isEqualTo(204);
        JsonNode appeal = api.get("/api/v1/sanctions", banned).body().get(0).get("appeal");
        assertThat(appeal.get("status").asString()).isEqualTo("REFUSED");
        assertThat(appeal.get("answer").asString()).isEqualTo("The sessions were posted as real ones.");
        assertThat(api.get("/api/v1/sanctions", banned).body().get(0).has("liftedAt")).isFalse();
        assertThat(api.get("/api/v1/progression", api.refresh(renewed.text("refreshToken")).text("accessToken"))
                        .code())
                .isEqualTo("account_banned");

        // A reviewer can still lift it. The next token lets the player back in.
        String lifting = "/api/v1/admin/sanctions/" + sanctionId + "/lifting";
        assertThat(api.put(lifting, Map.of("note", "Second chance."), reviewer.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.put(lifting, Map.of(), reviewer.accessToken()).status()).isEqualTo(204);
        SignedIn back = api.login(email, TestApi.PASSWORD);
        assertThat(back.body().get("user").get("banned").asBoolean()).isFalse();
        assertThat(api.get("/api/v1/progression", back.accessToken()).status()).isEqualTo(200);
        JsonNode over = api.get("/api/v1/sanctions", back.accessToken()).body().get(0);
        assertThat(over.has("liftedAt")).isTrue();
        // The refused appeal stays refused: lifting later is the reviewer's own doing.
        assertThat(over.get("appeal").get("status").asString()).isEqualTo("REFUSED");
        assertThat(api.get("/api/v1/admin/users/" + player.userId(), reviewer.accessToken())
                        .body()
                        .get("banned")
                        .asBoolean())
                .isFalse();
    }

    @Test
    void liftingASanctionAnswersTheAppealThatWaitsForIt() {
        String sanctionId = Ids.newId().toString();
        Map<String, Object> exclusion = Map.of(
                "userId", player.userId(), "kind", "LEADERBOARD_EXCLUSION", "reason", "Numbers nobody can check.");
        assertThat(api.put("/api/v1/admin/sanctions/" + sanctionId, exclusion, reviewer.accessToken()).status())
                .isEqualTo(200);
        // It keeps nobody from training.
        assertThat(api.get("/api/v1/progression", api.refresh(player.refreshToken()).text("accessToken"))
                        .status())
                .isEqualTo(200);
        assertThat(api.put("/api/v1/sanctions/" + sanctionId + "/appeal", Map.of("text", "Ask me for a video."), player.accessToken())
                        .status())
                .isEqualTo(200);
        assertThat(review(sanctionId)).isNotNull();

        assertThat(api.put(
                                "/api/v1/admin/sanctions/" + sanctionId + "/lifting",
                                Map.of("note", "Verified in person."),
                                reviewer.accessToken())
                        .status())
                .isEqualTo(204);

        JsonNode history = api.get("/api/v1/admin/sanctions?userId=" + player.userId(), reviewer.accessToken())
                .body();
        assertThat(history).hasSize(1);
        assertThat(history.get(0).has("liftedAt")).isTrue();
        assertThat(history.get(0).get("appeal").get("status").asString()).isEqualTo("GRANTED");
        assertThat(history.get(0).get("appeal").get("answer").asString()).isEqualTo("Verified in person.");
        // Nothing is left for the queue to decide.
        assertThat(review(sanctionId)).isNull();
        // Once it is lifted there is nothing to appeal against, and it can be imposed anew.
        String next = Ids.newId().toString();
        assertThat(api.put("/api/v1/admin/sanctions/" + next, exclusion, reviewer.accessToken()).status())
                .isEqualTo(200);
        assertThat(api.put("/api/v1/admin/sanctions/" + next + "/lifting", Map.of(), reviewer.accessToken()).status())
                .isEqualTo(204);
        Reply late = api.put("/api/v1/sanctions/" + next + "/appeal", Map.of("text", "Why?"), player.accessToken());
        assertThat(late.status()).isEqualTo(409);
        assertThat(late.code()).isEqualTo("sanction_lifted");
    }

    @Test
    void whatWasDecidedCanBeLookedBackAtAStretchAtATime() {
        String playerName = "lifter_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        api.patch("/api/v1/me", Map.of("username", playerName), player.accessToken());
        // The reviewer is shared between tests, and may have a name already.
        JsonNode me = api.get("/api/v1/me", reviewer.accessToken()).body();
        String reviewerName = me.has("username") ? me.get("username").asString() : null;
        if (reviewerName == null) {
            reviewerName = "judge_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            assertThat(api.patch("/api/v1/me", Map.of("username", reviewerName), reviewer.accessToken()).status())
                    .isEqualTo(200);
        }

        // 32 reviews, decided one after the other, the odd ones turned down. They are reports of
        // nothing, so that no module has anything to do about the decision.
        UUID user = UUID.fromString(player.userId());
        List<String> decided = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            UUID subject = Ids.newId();
            reviews.open(new ReviewRequested(
                    ReviewKind.REPORT, subject, user, Instant.now(), "Report number " + i + ".", List.of("A note."), null));
            String reviewId = review(subject.toString()).get("id").asString();
            Map<String, Object> decision = new HashMap<>();
            decision.put("approved", i % 2 == 0);
            if (i == 31) {
                decision.put("note", "  Nobody lifts that.  ");
            }
            assertThat(api.put("/api/v1/admin/reviews/" + reviewId + "/decision", decision, reviewer.accessToken())
                            .status())
                    .isEqualTo(204);
            decided.addFirst(reviewId);
        }
        // One that is withdrawn undecided is nobody's decision.
        UUID withdrawn = Ids.newId();
        reviews.open(new ReviewRequested(ReviewKind.REPORT, withdrawn, user, Instant.now(), "Gone.", List.of(), null));
        String withdrawnId = review(withdrawn.toString()).get("id").asString();
        reviews.withdraw(ReviewKind.REPORT, withdrawn, user);

        // The latest decision first, thirty at a time.
        Reply first = api.get("/api/v1/admin/reviews/decided", reviewer.accessToken());
        assertThat(first.status()).isEqualTo(200);
        assertThat(first.body().get("reviews")).hasSize(30);
        JsonNode latest = first.body().get("reviews").get(0);
        assertThat(latest.get("id").asString()).isEqualTo(decided.getFirst());
        assertThat(latest.get("kind").asString()).isEqualTo("REPORT");
        assertThat(latest.get("summary").asString()).isEqualTo("Report number 31.");
        assertThat(latest.get("notes")).extracting(JsonNode::asString).containsExactly("A note.");
        assertThat(latest.get("approved").asBoolean()).isFalse();
        assertThat(latest.get("note").asString()).isEqualTo("Nobody lifts that.");
        assertThat(latest.get("username").asString()).isEqualTo(playerName);
        assertThat(latest.get("decidedBy").asString()).isEqualTo(reviewerName);
        assertThat(latest.has("decidedAt")).isTrue();
        assertThat(first.body().get("reviews").get(1).get("approved").asBoolean()).isTrue();
        assertThat(first.body().get("reviews").get(1).has("note")).isFalse();

        // Other tests decide reviews too, so the rest is followed until all of these were seen.
        List<String> seen = new ArrayList<>();
        Reply stretch = first;
        while (true) {
            stretch.body().get("reviews").forEach(review -> seen.add(review.get("id").asString()));
            if (!stretch.body().has("next")) {
                break;
            }
            stretch = api.get("/api/v1/admin/reviews/decided?before=" + stretch.text("next"), reviewer.accessToken());
            assertThat(stretch.status()).isEqualTo(200);
        }
        assertThat(seen).doesNotHaveDuplicates().doesNotContain(withdrawnId);
        assertThat(seen.stream().filter(decided::contains).toList()).containsExactlyElementsOf(decided);

        assertThat(api.get("/api/v1/admin/reviews/decided?before=" + withdrawnId, reviewer.accessToken()).code())
                .isEqualTo("review_not_found");
        assertThat(api.get("/api/v1/admin/reviews/decided", player.accessToken()).status())
                .isEqualTo(403);
    }

    @Test
    void sanctionsAreImposedByAdminsOnlyAndNotOnThemselves() {
        Map<String, Object> ban = Map.of("userId", player.userId(), "kind", "BAN", "reason", "Because.");
        String path = "/api/v1/admin/sanctions/" + Ids.newId();

        assertThat(api.put(path, ban, player.accessToken()).status()).isEqualTo(403);
        assertThat(api.put(path, ban, null).status()).isEqualTo(401);
        assertThat(api.get("/api/v1/admin/sanctions?userId=" + player.userId(), player.accessToken()).status())
                .isEqualTo(403);
        assertThat(api.get("/api/v1/admin/reviews", player.accessToken()).status()).isEqualTo(403);
        assertThat(api.get("/api/v1/admin/reviews", null).status()).isEqualTo(401);
        assertThat(api.get("/api/v1/admin/users?username=a", player.accessToken()).status()).isEqualTo(403);
        assertThat(api.get("/api/v1/sanctions", null).status()).isEqualTo(401);

        Reply self = api.put(
                path, Map.of("userId", reviewer.userId(), "kind", "BAN", "reason", "Oops."), reviewer.accessToken());
        assertThat(self.status()).isEqualTo(409);
        assertThat(self.code()).isEqualTo("cannot_sanction_self");
        Reply nobody = api.put(
                path, Map.of("userId", Ids.newId().toString(), "kind", "BAN", "reason", "Who?"), reviewer.accessToken());
        assertThat(nobody.status()).isEqualTo(404);
        assertThat(nobody.code()).isEqualTo("user_not_found");
        Reply noWorkout = api.put(
                path,
                Map.of("userId", player.userId(), "kind", "XP_REVERSAL", "reason", "Which one?"),
                reviewer.accessToken());
        assertThat(noWorkout.status()).isEqualTo(400);
        assertThat(noWorkout.code()).isEqualTo("invalid_sanction");
        Map<String, Object> banWithWorkout = new HashMap<>(ban);
        banWithWorkout.put("workoutId", Ids.newId().toString());
        assertThat(api.put(path, banWithWorkout, reviewer.accessToken()).code()).isEqualTo("invalid_sanction");
        Reply noReason = api.put(
                path, Map.of("userId", player.userId(), "kind", "BAN", "reason", " "), reviewer.accessToken());
        assertThat(noReason.status()).isEqualTo(400);
        assertThat(noReason.code()).isEqualTo("validation_failed");

        // None of that sanctioned anyone.
        assertThat(api.get("/api/v1/sanctions", player.accessToken()).body()).isEmpty();
        Reply unknown = api.put("/api/v1/admin/sanctions/" + Ids.newId() + "/lifting", Map.of(), reviewer.accessToken());
        assertThat(unknown.status()).isEqualTo(404);
        assertThat(unknown.code()).isEqualTo("sanction_not_found");
        Reply noReview = api.put(
                "/api/v1/admin/reviews/" + Ids.newId() + "/decision", Map.of("approved", true), reviewer.accessToken());
        assertThat(noReview.status()).isEqualTo(404);
        assertThat(noReview.code()).isEqualTo("review_not_found");
        Reply undecided =
                api.put("/api/v1/admin/reviews/" + Ids.newId() + "/decision", Map.of(), reviewer.accessToken());
        assertThat(undecided.status()).isEqualTo(400);
        assertThat(undecided.code()).isEqualTo("validation_failed");
    }

    @Test
    void takingXpBackFromAWorkoutThatWasNeverPaidChangesNothing() {
        String workout = finishWorkout();
        await(() -> totalXp() == 200);
        SignedIn other = api.register(newEmail());

        // The workout is somebody else's: integrity finds nothing of this player's to revoke.
        assertThat(api.put(
                                "/api/v1/admin/sanctions/" + Ids.newId(),
                                Map.of(
                                        "userId", other.userId(),
                                        "kind", "XP_REVERSAL",
                                        "workoutId", workout,
                                        "reason", "Wrong player."),
                                reviewer.accessToken())
                        .status())
                .isEqualTo(200);

        await(() -> count("event_publication where serialized_event like '%' || ? || '%'", workout) == 0);
        assertThat(totalXp()).isEqualTo(200);
        assertThat(checkStatus(workout)).isEqualTo("CLEAR");
    }

    @Test
    void purgingAnAccountErasesItsSanctionsAndTheReviewsAboutIt() {
        String sanctionId = Ids.newId().toString();
        api.put(
                "/api/v1/admin/sanctions/" + sanctionId,
                Map.of("userId", player.userId(), "kind", "BAN", "reason", "Spam."),
                reviewer.accessToken());
        String banned = api.refresh(player.refreshToken()).text("accessToken");
        api.put("/api/v1/sanctions/" + sanctionId + "/appeal", Map.of("text", "Not me."), banned);
        assertThat(count("sanction where user_id = ?::uuid", player.userId())).isEqualTo(1);
        assertThat(count("review where user_id = ?::uuid", player.userId())).isEqualTo(1);

        // A banned account can still delete itself.
        assertThat(api.delete("/api/v1/me", banned).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", player.userId());
        purger.purgeDue();

        await(() -> count("sanction where user_id = ?::uuid", player.userId()) == 0
                && count("review where user_id = ?::uuid", player.userId()) == 0);
    }

    /** Stores a workout of the player, two full sets of bench press logged as they happened, and returns its id. */
    private String finishWorkout() {
        Instant finishedAt = Instant.now().minus(Duration.ofHours(1));
        Instant startedAt = finishedAt.minus(Duration.ofHours(1));
        List<Map<String, Object>> sets = new ArrayList<>();
        for (int i = 1; i <= 2; i++) {
            sets.add(Map.of(
                    "id", Ids.newId().toString(),
                    "exerciseId", benchPress,
                    "reps", 8,
                    "weightKg", 60,
                    "performedAt", startedAt.plusSeconds(i * 120L).toString()));
        }
        String id = Ids.newId().toString();
        Reply reply = api.put(
                "/api/v1/workouts/" + id,
                Map.of("startedAt", startedAt.toString(), "finishedAt", finishedAt.toString(), "sets", sets),
                player.accessToken());
        assertThat(reply.status()).isEqualTo(200);
        return id;
    }

    private long totalXp() {
        return api.get("/api/v1/progression", player.accessToken()).body().get("totalXp").asLong();
    }

    /** What progression says the workout paid, or null while it says nothing. */
    private JsonNode paid(String workoutId) {
        JsonNode paid = api.get("/api/v1/progression/workouts?workoutId=" + workoutId, player.accessToken())
                .body();
        return paid.isEmpty() ? null : paid.get(0);
    }

    private String checkStatus(String workoutId) {
        return api.get("/api/v1/integrity/workouts/" + workoutId, player.accessToken()).text("status");
    }

    private int trust() {
        return api.get("/api/v1/admin/integrity/players/" + player.userId(), reviewer.accessToken())
                .body()
                .get("trust")
                .asInt();
    }

    /** The open review of this subject as a reviewer sees it, or null when there is none. */
    private JsonNode review(String subjectId) {
        Reply reviews = api.get("/api/v1/admin/reviews", reviewer.accessToken());
        assertThat(reviews.status()).isEqualTo(200);
        for (JsonNode review : reviews.body()) {
            if (review.get("subjectId").asString().equals(subjectId)) {
                return review;
            }
        }
        return null;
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

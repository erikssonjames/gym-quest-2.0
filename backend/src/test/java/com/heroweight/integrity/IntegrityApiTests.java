package com.heroweight.integrity;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.integrity.assessment.Assessments;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.LoggedSet;
import com.heroweight.training.Skill;
import com.heroweight.training.WorkoutFinished;
import java.math.BigDecimal;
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
 * Integrity from the outside: a finished workout is assessed before it is paid, what was noted
 * about it can be read, and XP that is held waits in the review queue for an admin to decide.
 */
@ApiIntegrationTest
class IntegrityApiTests {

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
    Assessments assessments;

    TestApi api;
    SignedIn player;
    Map<String, String> exercises;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
        exercises = new HashMap<>();
        for (JsonNode exercise : api.get("/api/v1/exercises", player.accessToken()).body()) {
            exercises.put(exercise.get("slug").asString(), exercise.get("id").asString());
        }
    }

    @Test
    void aWorkoutLoggedAsItHappensIsPaidInFullAndHasNothingNoted() {
        String id = finish(anHourAgo(), 120, bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8));
        await(() -> totalXp() == 500);

        JsonNode check = check(id).body();
        assertThat(check.get("workoutId").asString()).isEqualTo(id);
        assertThat(check.get("status").asString()).isEqualTo("CLEAR");
        assertThat(check.get("logging").asString()).isEqualTo("LIVE");
        assertThat(check.get("notes")).isEmpty();

        // What was made of a workout is its owner's to see.
        SignedIn other = api.register(newEmail());
        Reply forOther = api.get("/api/v1/integrity/workouts/" + id, other.accessToken());
        assertThat(forOther.status()).isEqualTo(404);
        assertThat(forOther.code()).isEqualTo("check_not_found");
        assertThat(api.get("/api/v1/integrity/workouts/" + Ids.newId(), player.accessToken()).status())
                .isEqualTo(404);
        assertThat(api.get("/api/v1/integrity/workouts/" + id, null).status()).isEqualTo(401);
    }

    @Test
    void aWorkoutTypedInAfterwardsPaysHalfAndSaysWhy() {
        // Six sets, a second apart: nobody lifts like that.
        String id = finish(anHourAgo(), 1, bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8));
        await(() -> totalXp() == 300);

        JsonNode check = check(id).body();
        assertThat(check.get("status").asString()).isEqualTo("FLAGGED");
        assertThat(check.get("logging").asString()).isEqualTo("AFTERWARDS");
        assertThat(check.get("notes")).hasSize(1);
        assertThat(check.get("notes").get(0).get("rule").asString()).isEqualTo("HURRIED");
        assertThat(check.get("notes").get(0).get("severity").asString()).isEqualTo("INFO");
        assertThat(check.get("notes").get(0).get("message").asString()).contains("logged afterwards");
    }

    @Test
    void aWorkoutThatArrivesLateCountsForLessAndAfterAWeekForNothing() {
        String late = finish(Instant.now().minus(Duration.ofDays(3)), 120, bench(60, 8), bench(60, 8));
        await(() -> totalXp() == 100);
        assertThat(check(late).body().get("logging").asString()).isEqualTo("AFTERWARDS");
        assertThat(check(late).body().get("notes").get(0).get("rule").asString()).isEqualTo("LATE");

        String tooLate = finish(Instant.now().minus(Duration.ofDays(8)), 120, bench(60, 8), bench(60, 8));
        // It is settled, with nothing.
        await(() -> paid(tooLate) != null);
        assertThat(paid(tooLate).get("xp").asLong()).isZero();
        assertThat(paid(tooLate).has("heldXp")).isFalse();
        assertThat(totalXp()).isEqualTo(100);
        assertThat(check(tooLate).body().get("logging").asString()).isEqualTo("TOO_LATE");
        assertThat(check(tooLate).body().get("notes").get(0).get("rule").asString()).isEqualTo("TOO_LATE");
    }

    @Test
    void lightSetsPayLessOnceThePlayerHasABaseline() {
        // Nothing to compare with yet: the empty-handed sets of the first two workouts pay in full.
        finishAndAwait(anHourAgo(), bench(30, 8), bench(100, 8), bench(100, 8));
        finishAndAwait(anHourAgo(), bench(30, 8), bench(100, 8), bench(100, 8));
        assertThat(totalXp()).isEqualTo(600);

        // From the third on, 30 kg is a warm-up for somebody who presses 100: it pays half.
        String third = finishAndAwait(anHourAgo(), bench(30, 8), bench(100, 8), bench(120, 8));
        assertThat(paid(third).get("xp").asLong()).isEqualTo(50 + 100 + 100);
        assertThat(check(third).body().get("status").asString()).isEqualTo("CLEAR");
    }

    @Test
    void aJumpFarAboveThePlayersOwnBaselineHoldsTheXpUntilAReviewerLetsItThrough() {
        finishAndAwait(anHourAgo(), bench(60, 8), bench(60, 8), bench(60, 8));
        finishAndAwait(anHourAgo(), bench(60, 8), bench(60, 8), bench(60, 8));
        assertThat(totalXp()).isEqualTo(600);

        // 60 kg twice, and then 150.
        String id = finishAndAwait(anHourAgo(), bench(150, 8), bench(150, 8), bench(150, 8));

        // The XP is set aside, and the player is told why.
        assertThat(totalXp()).isEqualTo(600);
        assertThat(paid(id).get("xp").asLong()).isZero();
        assertThat(paid(id).get("heldXp").asLong()).isEqualTo(300);
        JsonNode check = check(id).body();
        assertThat(check.get("status").asString()).isEqualTo("HELD");
        assertThat(check.get("logging").asString()).isEqualTo("LIVE");
        assertThat(check.get("notes")).hasSize(1);
        assertThat(check.get("notes").get(0).get("rule").asString()).isEqualTo("LOAD_JUMP");
        assertThat(check.get("notes").get(0).get("severity").asString()).isEqualTo("SEVERE");
        String jump = "Bench Press: 150 kg × 8 works out at 190 kg for one rep. "
                + "The best of the earlier sessions works out at 76 kg.";
        assertThat(check.get("notes").get(0).get("message").asString()).isEqualTo(jump);

        // It joins the review queue, described in sentences: what it is, what was noted, and how
        // far the player is trusted.
        SignedIn reviewer = reviewer();
        await(() -> review(reviewer, id) != null);
        JsonNode review = review(reviewer, id);
        assertThat(review.get("kind").asString()).isEqualTo("HELD_XP");
        assertThat(review.get("userId").asString()).isEqualTo(player.userId());
        assertThat(review.has("username")).isFalse();
        assertThat(review.get("summary").asString()).isEqualTo("A session of 3 sets, 3,600 kg in all. Its XP is held.");
        assertThat(review.get("notes"))
                .extracting(JsonNode::asString)
                .containsExactly(jump, "Trust score of the player: %d of 100.".formatted(50 + 2 - 15));
        assertThat(review.has("occurredAt")).isTrue();
        assertThat(review.has("openedAt")).isTrue();
        assertThat(review.has("videoId")).isFalse();
        String username = "lifter_" + player.userId().substring(24);
        assertThat(api.patch("/api/v1/me", Map.of("username", username), player.accessToken()).status())
                .isEqualTo(200);
        assertThat(review(reviewer, id).get("username").asString()).isEqualTo(username);

        String decision = "/api/v1/admin/reviews/" + review.get("id").asString() + "/decision";
        assertThat(api.put(decision, Map.of("approved", true), reviewer.accessToken()).status())
                .isEqualTo(204);

        // The XP follows through the outbox: the queue tells integrity, integrity tells progression.
        await(() -> totalXp() == 900);
        assertThat(paid(id).get("xp").asLong()).isEqualTo(300);
        assertThat(paid(id).has("heldXp")).isFalse();
        assertThat(check(id).body().get("status").asString()).isEqualTo("APPROVED");
        assertThat(review(reviewer, id)).isNull();

        // The same decision again is fine. The other one comes too late.
        assertThat(api.put(decision, Map.of("approved", true), reviewer.accessToken()).status())
                .isEqualTo(204);
        Reply changedMind = api.put(decision, Map.of("approved", false), reviewer.accessToken());
        assertThat(changedMind.status()).isEqualTo(409);
        assertThat(changedMind.code()).isEqualTo("review_closed");
        assertThat(totalXp()).isEqualTo(900);
    }

    @Test
    void heldXpThatAReviewerTurnsDownIsNeverPaidAndCostsTrust() {
        finishAndAwait(anHourAgo(), bench(60, 8), bench(60, 8), bench(60, 8));
        finishAndAwait(anHourAgo(), bench(60, 8), bench(60, 8), bench(60, 8));
        String id = finishAndAwait(anHourAgo(), bench(150, 8), bench(150, 8), bench(150, 8));
        SignedIn reviewer = reviewer();
        await(() -> review(reviewer, id) != null);

        Reply refused = api.put(
                "/api/v1/admin/reviews/" + review(reviewer, id).get("id").asString() + "/decision",
                Map.of("approved", false, "note", "Two and a half times last week's bench."),
                reviewer.accessToken());
        assertThat(refused.status()).isEqualTo(204);

        await(() -> check(id).body().get("status").asString().equals("REJECTED") && paid(id) == null);
        assertThat(totalXp()).isEqualTo(600);
        // Who decided, and why, is kept with the workout's assessment and with the review.
        String decided = reviewer.userId() + " Two and a half times last week's bench.";
        assertThat(jdbc.queryForObject(
                        "select reviewed_by::text || ' ' || review_note from workout_assessment where id = ?::uuid",
                        String.class,
                        id))
                .isEqualTo(decided);
        assertThat(jdbc.queryForObject(
                        "select decided_by::text || ' ' || decision_note from review "
                                + "where subject_id = ?::uuid and status = 'REJECTED'",
                        String.class,
                        id))
                .isEqualTo(decided);

        // The refused numbers did not become the baseline, and the player's trust is down to 27.
        // 85 kg is a jump that would only have been noted before; now it is held.
        String next = finishAndAwait(anHourAgo(), bench(85, 8), bench(85, 8));
        assertThat(paid(next).get("heldXp").asLong()).isEqualTo(200);
        JsonNode check = check(next).body();
        assertThat(check.get("status").asString()).isEqualTo("HELD");
        assertThat(check.get("notes").get(0).get("severity").asString()).isEqualTo("WARNING");
        await(() -> review(reviewer, next) != null);
        assertThat(review(reviewer, next).get("notes").get(1).asString())
                .isEqualTo("Trust score of the player: %d of 100.".formatted(50 + 2 - 25 - 15));
    }

    @Test
    void deletingAHeldWorkoutTakesItOutOfTheQueueAndKeepsTheFlag() {
        finishAndAwait(anHourAgo(), bench(60, 8), bench(60, 8), bench(60, 8));
        finishAndAwait(anHourAgo(), bench(60, 8), bench(60, 8), bench(60, 8));
        String id = finishAndAwait(anHourAgo(), bench(150, 8), bench(150, 8), bench(150, 8));
        SignedIn reviewer = reviewer();
        await(() -> review(reviewer, id) != null);
        String reviewId = review(reviewer, id).get("id").asString();

        assertThat(api.delete("/api/v1/workouts/" + id, player.accessToken()).status()).isEqualTo(204);

        await(() -> review(reviewer, id) == null);
        Reply decided = api.put(
                "/api/v1/admin/reviews/" + reviewId + "/decision", Map.of("approved", true), reviewer.accessToken());
        assertThat(decided.status()).isEqualTo(409);
        assertThat(decided.code()).isEqualTo("review_closed");
        await(() -> paid(id) == null);
        assertThat(totalXp()).isEqualTo(600);

        // The assessment and its flag outlive the workout; what it lifted leaves the player's history.
        assertThat(jdbc.queryForObject(
                        "select status from workout_assessment where id = ?::uuid and deleted_at is not null",
                        String.class,
                        id))
                .isEqualTo("HELD");
        assertThat(count("integrity_flag where workout_id = ?::uuid", id)).isEqualTo(1);
        assertThat(count("exercise_record where workout_id = ?::uuid", id)).isZero();
    }

    @Test
    void aReviewersDecisionAboutAWorkoutThatIsNoLongerHeldChangesNothing() {
        UUID playerId = UUID.fromString(player.userId());
        String clear = finishAndAwait(anHourAgo(), bench(60, 8), bench(60, 8));

        // A decision can reach integrity twice, or after the player deleted the workout. Neither
        // makes anything of a workout that is not waiting for one.
        assessments.review(playerId, UUID.fromString(clear), false, Ids.newId(), null);
        assessments.review(playerId, Ids.newId(), true, Ids.newId(), null);

        assertThat(check(clear).body().get("status").asString()).isEqualTo("CLEAR");
        assertThat(totalXp()).isEqualTo(200);
        assertThat(count("event_publication where serialized_event like '%WorkoutReviewed%' and serialized_event like '%' || ? || '%'", clear))
                .isZero();
    }

    @Test
    void aReviewerReadsHowAPlayerHasFaredAndPlayersDoNot() {
        String clear = finishAndAwait(anHourAgo(), bench(60, 8), bench(60, 8));
        String hurried = finish(anHourAgo(), 1, bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8));
        await(() -> paid(hurried) != null);
        String record = "/api/v1/admin/integrity/players/" + player.userId();

        assertThat(api.get(record, player.accessToken()).status()).isEqualTo(403);
        assertThat(api.get(record, null).status()).isEqualTo(401);

        SignedIn reviewer = reviewer();
        JsonNode read = api.get(record, reviewer.accessToken()).body();
        assertThat(read.get("trust").asInt()).isEqualTo(52);
        assertThat(read.get("workouts")).hasSize(2);
        JsonNode second = byWorkout(read.get("workouts"), hurried);
        assertThat(second.get("status").asString()).isEqualTo("FLAGGED");
        assertThat(second.get("logging").asString()).isEqualTo("AFTERWARDS");
        assertThat(second.get("setCount").asInt()).isEqualTo(5);
        assertThat(second.get("volumeKg").decimalValue()).isEqualByComparingTo("2400");
        assertThat(second.get("notes").get(0).get("rule").asString()).isEqualTo("HURRIED");
        assertThat(byWorkout(read.get("workouts"), clear).get("notes")).isEmpty();

        // A deleted workout is no longer listed. Nothing is known about a player who never trained.
        assertThat(api.delete("/api/v1/workouts/" + clear, player.accessToken()).status()).isEqualTo(204);
        await(() -> api.get(record, reviewer.accessToken()).body().get("workouts").size() == 1);
        JsonNode stranger = api.get("/api/v1/admin/integrity/players/" + Ids.newId(), reviewer.accessToken())
                .body();
        assertThat(stranger.get("trust").asInt()).isEqualTo(50);
        assertThat(stranger.get("workouts")).isEmpty();
    }

    @Test
    void aWorkoutDeletedBeforeItWasAssessedIsNeverAssessed() {
        UUID userId = UUID.fromString(player.userId());
        UUID workoutId = Ids.newId();
        Instant end = anHourAgo();
        WorkoutFinished finished = new WorkoutFinished(
                workoutId,
                userId,
                end.minusSeconds(3600),
                end,
                Instant.now(),
                List.of(new LoggedSet(
                        UUID.fromString(exercises.get("bench-press")),
                        "Bench Press",
                        ExerciseKind.WEIGHTS,
                        Skill.PUSH,
                        8,
                        BigDecimal.valueOf(60),
                        null,
                        end.minusSeconds(600))));

        // The deletion overtakes the assessment: both travel through the outbox, on threads of their own.
        assessments.forget(userId, workoutId);
        assessments.forget(userId, workoutId);
        assessments.assess(finished);

        assertThat(check(workoutId.toString()).status()).isEqualTo(404);
        assertThat(count("exercise_record where workout_id = ?::uuid", workoutId.toString()))
                .isZero();
        assertThat(count("event_publication where serialized_event like '%' || ? || '%'", workoutId.toString()))
                .isZero();
        assertThat(totalXp()).isZero();

        // Assessing a workout twice does it once.
        WorkoutFinished another = new WorkoutFinished(
                Ids.newId(), userId, finished.startedAt(), end, Instant.now(), finished.sets());
        assessments.assess(another);
        assessments.assess(another);
        await(() -> totalXp() == 100);
        assertThat(count("workout_assessment where id = ?::uuid", another.workoutId().toString()))
                .isEqualTo(1);
    }

    @Test
    void purgingAnAccountErasesItsIntegrityData() {
        SignedIn bystander = api.register(newEmail());
        String kept = finishAs(bystander, anHourAgo(), 1, bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8));
        finish(anHourAgo(), 1, bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8), bench(60, 8));
        await(() -> totalXp() == 250
                && count("integrity_flag where user_id = ?::uuid", player.userId()) == 1
                && count("exercise_record where user_id = ?::uuid", player.userId()) == 1
                && count("integrity_flag where workout_id = ?::uuid", kept) == 1);

        assertThat(api.delete("/api/v1/me", player.accessToken()).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", player.userId());
        purger.purgeDue();

        await(() -> count("workout_assessment where user_id = ?::uuid", player.userId()) == 0
                && count("integrity_flag where user_id = ?::uuid", player.userId()) == 0
                && count("exercise_record where user_id = ?::uuid", player.userId()) == 0);
        assertThat(count("workout_assessment where id = ?::uuid", kept)).isEqualTo(1);
        assertThat(count("integrity_flag where workout_id = ?::uuid", kept)).isEqualTo(1);
    }

    private static Instant anHourAgo() {
        return Instant.now().minus(Duration.ofHours(1));
    }

    /** A set of bench press, still without its id and its time. */
    private Map<String, Object> bench(double weightKg, int reps) {
        Map<String, Object> set = new HashMap<>();
        set.put("exerciseId", exercises.get("bench-press"));
        set.put("reps", reps);
        set.put("weightKg", weightKg);
        return set;
    }

    /**
     * Stores a workout of the player that took the hour before {@code finishedAt}, its sets done
     * {@code secondsApart} apart, and returns its id.
     */
    @SafeVarargs
    private String finish(Instant finishedAt, int secondsApart, Map<String, Object>... sets) {
        return finishAs(player, finishedAt, secondsApart, sets);
    }

    @SafeVarargs
    private String finishAs(SignedIn user, Instant finishedAt, int secondsApart, Map<String, Object>... sets) {
        Instant startedAt = finishedAt.minus(Duration.ofHours(1));
        List<Map<String, Object>> timed = new ArrayList<>();
        for (int i = 0; i < sets.length; i++) {
            Map<String, Object> set = new HashMap<>(sets[i]);
            set.put("id", Ids.newId().toString());
            set.put("performedAt", startedAt.plusSeconds((long) (i + 1) * secondsApart).toString());
            timed.add(set);
        }
        String id = Ids.newId().toString();
        Reply reply = api.put(
                "/api/v1/workouts/" + id,
                Map.of("startedAt", startedAt.toString(), "finishedAt", finishedAt.toString(), "sets", timed),
                user.accessToken());
        assertThat(reply.status()).isEqualTo(200);
        return id;
    }

    /**
     * Stores a workout that was logged as it happened and waits until the ledger has heard of it,
     * so that the next workout is compared with this one.
     */
    @SafeVarargs
    private String finishAndAwait(Instant finishedAt, Map<String, Object>... sets) {
        String id = finish(finishedAt, 120, sets);
        await(() -> paid(id) != null);
        return id;
    }

    private Reply check(String workoutId) {
        return api.get("/api/v1/integrity/workouts/" + workoutId, player.accessToken());
    }

    /** What progression says the workout paid, or null while it says nothing. */
    private JsonNode paid(String workoutId) {
        JsonNode paid = api.get("/api/v1/progression/workouts?workoutId=" + workoutId, player.accessToken())
                .body();
        return paid.isEmpty() ? null : paid.get(0);
    }

    private long totalXp() {
        return api.get("/api/v1/progression", player.accessToken()).body().get("totalXp").asLong();
    }

    /** The admin of this test class. Whichever test needs them first signs them up. */
    private SignedIn reviewer() {
        try {
            return api.login(REVIEWER_EMAIL, TestApi.PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(REVIEWER_EMAIL);
        }
    }

    /** The open review of this workout as a reviewer sees it, or null when there is none. */
    private JsonNode review(SignedIn reviewer, String workoutId) {
        Reply reviews = api.get("/api/v1/admin/reviews", reviewer.accessToken());
        assertThat(reviews.status()).isEqualTo(200);
        for (JsonNode review : reviews.body()) {
            if (review.get("subjectId").asString().equals(workoutId)) {
                return review;
            }
        }
        return null;
    }

    private static JsonNode byWorkout(JsonNode workouts, String workoutId) {
        for (JsonNode workout : workouts) {
            if (workout.get("workoutId").asString().equals(workoutId)) {
                return workout;
            }
        }
        throw new AssertionError("no workout " + workoutId + " in " + workouts);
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

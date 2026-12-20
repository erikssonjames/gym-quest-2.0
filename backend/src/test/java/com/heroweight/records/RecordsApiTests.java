package com.heroweight.records;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.integrity.Logging;
import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.platform.Ids;
import com.heroweight.records.personal.RecordBook;
import com.heroweight.records.rules.RecordRules;
import com.heroweight.records.rules.RecordRulesInForce;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.ScriptedVideoInspector;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.LoggedSet;
import com.heroweight.training.Skill;
import com.heroweight.training.WorkoutFinished;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Records from the outside: a finished workout sets personal records, a deleted one takes them
 * back, and a set gets on a leaderboard with a video a reviewer accepts. What other modules report
 * about a workout that is not easily staged over HTTP (held XP, a revocation, events out of order)
 * is handed to records directly.
 *
 * <p>Every test class shares one database, and a leaderboard is everybody's. So each test here
 * that reads a ranking has a board to itself.
 */
@ApiIntegrationTest
class RecordsApiTests {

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
    RecordBook book;

    @Autowired
    RecordRulesInForce rulesInForce;

    final HttpClient http = HttpClient.newHttpClient();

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
    void aLiftIsSetAgainstThePlayersOwnWeightWhenTheyToldIt() {
        finish(player, minutesAgo(30), set("bench-press", 5, 100, null), set("pull-up", 8, 10, null));
        await(() -> records(player).size() == 2);
        assertThat(record(player, "bench-press", "WEIGHT").has("timesBodyweight")).isFalse();

        api.put("/api/v1/me/bodyweight", Map.of("kg", 80, "consent", true), player.accessToken());

        assertThat(record(player, "bench-press", "WEIGHT").get("timesBodyweight").asDouble())
                .isEqualTo(1.25);
        assertThat(record(player, "bench-press", "ONE_REP_MAX").has("timesBodyweight")).isTrue();
        // Weight added to a pull-up is not a lift next to the body's own.
        assertThat(record(player, "pull-up", "WEIGHT").has("timesBodyweight")).isFalse();
        assertThat(record(player, "pull-up", "REPS").has("timesBodyweight")).isFalse();
        // And where the record is shown as what could be handed in for a leaderboard, it is left out.
        assertThat(board(player, "bench-press").get("personalBest").has("timesBodyweight"))
                .isFalse();

        api.delete("/api/v1/me/bodyweight", player.accessToken());
        assertThat(record(player, "bench-press", "WEIGHT").has("timesBodyweight")).isFalse();
    }

    @Test
    void theHistoryOfAnExerciseIsAMembersAndFollowsTheWorkoutsThatCount() {
        String first = finish(
                player,
                minutesAgo(50),
                set("bench-press", 8, 60, null),
                set("bench-press", 5, 65, null),
                set("pull-up", 10, null, null),
                set("plank", null, null, 60));
        String second = finish(player, minutesAgo(20), set("bench-press", 8, 65, null));
        await(() -> recordsOf(player, second).size() > 0);

        Reply refused = history(player, "bench-press");
        assertThat(refused.status()).isEqualTo(402);
        assertThat(refused.code()).isEqualTo("membership_required");

        givePlus(player);
        Reply reply = history(player, "bench-press");
        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.text("exerciseName")).isEqualTo("Bench Press");
        assertThat(reply.text("kind")).isEqualTo("WEIGHTS");
        JsonNode sessions = reply.body().get("sessions");
        assertThat(sessions).extracting(session -> session.get("workoutId").asString())
                .containsExactly(first, second);
        JsonNode earliest = sessions.get(0);
        assertThat(earliest.get("sets").asInt()).isEqualTo(2);
        // 60 × 8 + 65 × 5, and nothing of the other exercises.
        assertThat(earliest.get("volumeKg").asDouble()).isEqualTo(805);
        assertThat(earliest.get("bests")).extracting(best -> best.get("measure").asString())
                .containsExactly("WEIGHT", "ONE_REP_MAX");
        assertThat(earliest.get("bests").get(0).get("value").asDouble()).isEqualTo(65);
        assertThat(earliest.get("bests").get(0).get("reps").asInt()).isEqualTo(5);

        // Sets without weight have no volume.
        JsonNode plank = history(player, "plank").body().get("sessions").get(0);
        assertThat(plank.get("volumeKg").asDouble()).isZero();
        assertThat(plank.get("bests").get(0).get("value").asDouble()).isEqualTo(60);

        // A deleted workout goes from it, like its records do.
        assertThat(api.delete("/api/v1/workouts/" + first, player.accessToken()).status()).isEqualTo(204);
        await(() -> history(player, "bench-press").body().get("sessions").size() == 1);
        assertThat(history(player, "plank").code()).isEqualTo("exercise_not_done");
        assertThat(history(player, "back-squat").code()).isEqualTo("exercise_not_done");
    }

    @Test
    void theHistoryLeavesOutWhatWasTakenBackAndWhatAnotherPlayerDid() {
        String counts = finish(player, minutesAgo(50), set("bench-press", 8, 60, null));
        String revoked = finish(player, minutesAgo(20), set("bench-press", 8, 60, null));
        SignedIn other = api.register(newEmail());
        finish(other, minutesAgo(30), set("bench-press", 8, 70, null));
        givePlus(player);
        await(() -> history(player, "bench-press").status() == 200
                && history(player, "bench-press").body().get("sessions").size() == 2);

        assertThat(book.revoke(UUID.fromString(player.userId()), UUID.fromString(revoked))).isTrue();

        assertThat(history(player, "bench-press").body().get("sessions"))
                .extracting(session -> session.get("workoutId").asString())
                .containsExactly(counts);
        assertThat(api.get("/api/v1/records/exercises/" + exercises.get("bench-press") + "/history", null)
                        .status())
                .isEqualTo(401);
    }

    @Test
    void aRecordIsTheBestSetAmongTheWorkoutsThatCount() {
        String first = finish(
                player,
                minutesAgo(40),
                set("bench-press", 8, 60, null),
                set("bench-press", 8, 60, null),
                set("pull-up", 10, null, null),
                set("plank", null, null, 60));
        await(() -> records(player).size() == 3);

        // The latest record first; these are of one workout, so by name.
        JsonNode records = records(player);
        assertThat(records).extracting(exercise -> exercise.get("exerciseName").asString())
                .containsExactly("Bench Press", "Plank", "Pull-Up");
        JsonNode bench = records.get(0);
        assertThat(bench.get("exerciseId").asString()).isEqualTo(exercises.get("bench-press"));
        assertThat(bench.get("kind").asString()).isEqualTo("WEIGHTS");
        assertThat(bench.get("boardId").asString()).isEqualTo("bench-press");
        assertThat(bench.get("records")).extracting(record -> record.get("measure").asString())
                .containsExactly("WEIGHT", "ONE_REP_MAX");
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(60);
        assertThat(record(player, "bench-press", "WEIGHT").get("reps").asInt()).isEqualTo(8);
        assertThat(record(player, "bench-press", "WEIGHT").get("workoutId").asString()).isEqualTo(first);
        // 60 kg eight times: 60 * 38/30.
        assertThat(record(player, "bench-press", "ONE_REP_MAX").get("value").asDouble()).isEqualTo(76);
        assertThat(record(player, "pull-up", "REPS").get("value").asDouble()).isEqualTo(10);
        assertThat(record(player, "pull-up", "REPS").has("weightKg")).isFalse();
        assertThat(record(player, "plank", "SECONDS").get("value").asDouble()).isEqualTo(60);
        assertThat(record(player, "plank", "SECONDS").get("seconds").asInt()).isEqualTo(60);
        // The first time an exercise is done there is nothing to beat.
        assertThat(recordsOf(player, first)).isEmpty();

        // The next workout beats some of it.
        String second = finish(
                player,
                minutesAgo(20),
                set("bench-press", 5, 65, null),
                set("bench-press", 10, 60, null),
                set("pull-up", 8, null, null),
                set("pull-up", 6, 10, null),
                set("plank", null, null, 75));
        await(() -> recordsOf(player, second).size() == 3);

        JsonNode broken = recordsOf(player, second);
        assertThat(broken).extracting(record -> record.get("exerciseName").asString() + " " + record.get("measure").asString())
                .containsExactly("Bench Press WEIGHT", "Bench Press ONE_REP_MAX", "Plank SECONDS");
        assertThat(broken.get(0).get("value").asDouble()).isEqualTo(65);
        assertThat(broken.get(0).get("previous").asDouble()).isEqualTo(60);
        // The estimate comes from the lighter set: 60 * 40/30 against 65 * 35/30.
        assertThat(broken.get(1).get("value").asDouble()).isEqualTo(80);
        assertThat(broken.get(1).get("weightKg").asDouble()).isEqualTo(60);
        assertThat(broken.get(1).get("previous").asDouble()).isEqualTo(76);
        assertThat(broken.get(2).get("value").asDouble()).isEqualTo(75);
        assertThat(broken.get(2).get("previous").asDouble()).isEqualTo(60);
        assertThat(record(player, "bench-press", "WEIGHT").get("workoutId").asString()).isEqualTo(second);
        // Fewer pull-ups are no record, and the first weight added to them has nothing to beat.
        assertThat(record(player, "pull-up", "REPS").get("workoutId").asString()).isEqualTo(first);
        assertThat(record(player, "pull-up", "WEIGHT").get("value").asDouble()).isEqualTo(10);
        assertThat(recordsOf(player, first)).isEmpty();

        // Nobody reads somebody else's.
        SignedIn other = api.register(newEmail());
        assertThat(recordsOf(other, second)).isEmpty();
        assertThat(records(other)).isEmpty();

        // A deleted workout takes its records with it, and the ones before are the records again.
        assertThat(api.delete("/api/v1/workouts/" + second, player.accessToken()).status()).isEqualTo(204);
        await(() -> record(player, "bench-press", "WEIGHT").get("workoutId").asString().equals(first));
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(60);
        assertThat(record(player, "bench-press", "ONE_REP_MAX").get("value").asDouble()).isEqualTo(76);
        assertThat(record(player, "plank", "SECONDS").get("value").asDouble()).isEqualTo(60);
        assertThat(record(player, "pull-up", "WEIGHT")).isNull();
        assertThat(recordsOf(player, second)).isEmpty();
    }

    @Test
    void aWorkoutCountsOnIntegritysWordWhicheverModuleIsHeardFirst() {
        UUID user = UUID.fromString(player.userId());

        // Training first, then integrity.
        UUID first = Ids.newId();
        assertThat(book.finished(finished(first, user, 100, minutesAgo(50)))).isFalse();
        assertThat(record(player, "bench-press", "WEIGHT")).isNull();
        assertThat(book.assessed(assessed(first, user, false, Logging.LIVE, minutesAgo(50)))).isTrue();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(100);
        // Either of them a second time changes nothing.
        assertThat(book.finished(finished(first, user, 300, minutesAgo(50)))).isFalse();
        assertThat(book.assessed(assessed(first, user, true, Logging.TOO_LATE, minutesAgo(50)))).isFalse();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(100);

        // Integrity first, then training.
        UUID second = Ids.newId();
        assertThat(book.assessed(assessed(second, user, false, Logging.AFTERWARDS, minutesAgo(40)))).isFalse();
        assertThat(book.finished(finished(second, user, 110, minutesAgo(40)))).isTrue();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(110);
        // One rep is its own estimate, so both of the lift's records fell.
        assertThat(recordsOf(player, second.toString())).hasSize(2);

        // Held XP: no record until a reviewer lets it through, and none if they do not.
        UUID held = Ids.newId();
        book.finished(finished(held, user, 120, minutesAgo(30)));
        assertThat(book.assessed(assessed(held, user, true, Logging.LIVE, minutesAgo(30)))).isFalse();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(110);
        assertThat(book.review(user, held, true)).isTrue();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(120);
        UUID turnedDown = Ids.newId();
        book.finished(finished(turnedDown, user, 200, minutesAgo(25)));
        book.assessed(assessed(turnedDown, user, true, Logging.LIVE, minutesAgo(25)));
        assertThat(book.review(user, turnedDown, false)).isFalse();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(120);

        // A reviewer takes the XP of the best one back, and gives it back.
        assertThat(book.revoke(user, held)).isTrue();
        assertThat(book.revoke(user, held)).isFalse();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(110);
        assertThat(book.reinstate(user, held)).isTrue();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(120);

        // Received too late, it never counts.
        UUID late = Ids.newId();
        book.finished(finished(late, user, 250, minutesAgo(20)));
        assertThat(book.assessed(assessed(late, user, false, Logging.TOO_LATE, minutesAgo(20)))).isFalse();
        // Deleted before anything was heard of it, neither.
        UUID gone = Ids.newId();
        assertThat(book.delete(user, gone)).isFalse();
        assertThat(book.finished(finished(gone, user, 260, minutesAgo(10)))).isFalse();
        assertThat(book.assessed(assessed(gone, user, false, Logging.LIVE, minutesAgo(10)))).isFalse();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(120);

        // And a deleted one stops.
        assertThat(book.delete(user, held)).isTrue();
        assertThat(book.delete(user, held)).isFalse();
        assertThat(record(player, "bench-press", "WEIGHT").get("value").asDouble()).isEqualTo(110);
    }

    @Test
    void aSetGetsOnALeaderboardWithAVideoAReviewerAccepts() {
        SignedIn reviewer = reviewer();
        String name = named(player);
        String workout = finish(player, minutesAgo(40), set("deadlift", 1, 150, null));
        await(() -> board(player, "deadlift").has("personalBest"));

        // Every board, in a fixed order, with what the player could hand in.
        JsonNode overview = overview(player);
        assertThat(overview.get("division").asString()).isEqualTo("OPEN");
        assertThat(overview.get("leftOut").asBoolean()).isFalse();
        assertThat(overview.get("boards")).extracting(board -> board.get("id").asString())
                .containsExactly(
                        "back-squat", "bench-press", "deadlift", "overhead-press", "pull-up", "chin-up", "push-up",
                        "dip", "plank", "dead-hang", "l-sit", "handstand-hold");
        JsonNode deadlift = board(player, "deadlift");
        assertThat(deadlift.get("exerciseId").asString()).isEqualTo(exercises.get("deadlift"));
        assertThat(deadlift.get("measure").asString()).isEqualTo("WEIGHT");
        assertThat(deadlift.get("standard").asString()).startsWith("One repetition from the floor.");
        assertThat(deadlift.get("personalBest").get("value").asDouble()).isEqualTo(150);
        assertThat(deadlift.get("personalBest").get("workoutId").asString()).isEqualTo(workout);
        assertThat(deadlift.has("entry")).isFalse();
        assertThat(deadlift.has("submission")).isFalse();
        assertThat(board(player, "bench-press").has("personalBest")).isFalse();

        // What cannot be handed in.
        String firstVideo = uploadAndAwaitReady(player, 20);
        assertThat(submit(player, "deadlift", Ids.newId().toString(), Ids.newId().toString(), firstVideo).code())
                .isEqualTo("workout_not_counted");
        assertThat(submit(player, "bench-press", Ids.newId().toString(), workout, firstVideo).code())
                .isEqualTo("no_set_for_board");
        assertThat(submit(player, "no-such-board", Ids.newId().toString(), workout, firstVideo).code())
                .isEqualTo("board_not_found");
        assertThat(submit(player, "deadlift", Ids.newId().toString(), workout, Ids.newId().toString()).code())
                .isEqualTo("video_not_ready");
        // Nor somebody else's workout.
        SignedIn rival = api.register(newEmail());
        String rivalName = named(rival);
        assertThat(submit(rival, "deadlift", Ids.newId().toString(), workout, uploadAndAwaitReady(rival, 20)).code())
                .isEqualTo("workout_not_counted");

        // Handed in, it waits for a reviewer.
        String first = Ids.newId().toString();
        Reply sent = submit(player, "deadlift", first, workout, firstVideo);
        assertThat(sent.status()).isEqualTo(200);
        assertThat(sent.body().get("submission").get("id").asString()).isEqualTo(first);
        assertThat(sent.body().get("submission").get("status").asString()).isEqualTo("PENDING");
        assertThat(sent.body().get("submission").get("value").asDouble()).isEqualTo(150);
        assertThat(sent.body().get("submission").get("workoutId").asString()).isEqualTo(workout);
        assertThat(sent.body().has("entry")).isFalse();
        // The phone names the submission, so sending it again hands in nothing new.
        assertThat(submit(player, "deadlift", first, workout, firstVideo).status()).isEqualTo(200);
        String secondVideo = uploadAndAwaitReady(player, 20);
        assertThat(submit(player, "deadlift", first, workout, secondVideo).code()).isEqualTo("submission_mismatch");
        assertThat(submit(player, "deadlift", Ids.newId().toString(), workout, secondVideo).code())
                .isEqualTo("already_submitted");

        // The reviewer reads what it is, what it has to show, and what was logged.
        await(() -> review(reviewer, first) != null);
        JsonNode review = review(reviewer, first);
        assertThat(review.get("kind").asString()).isEqualTo("RECORD_VIDEO");
        assertThat(review.get("videoId").asString()).isEqualTo(firstVideo);
        assertThat(review.get("username").asString()).isEqualTo(name);
        assertThat(review.get("summary").asString()).isEqualTo("A video for the Deadlift leaderboard: 150 kg.");
        assertThat(review.get("notes").get(0).asString()).startsWith("It has to show: One repetition from the floor.");
        assertThat(review.get("notes").get(1).asString()).isEqualTo("The set as the player logged it: 150 kg for 1 rep.");
        assertThat(review.get("notes").get(2).asString()).isEqualTo("The player is not on this leaderboard yet.");
        assertThat(table(player, "deadlift", "OPEN").get("players").asInt()).isZero();

        // Turned down: the player reads why, and can hand in another.
        decide(reviewer, review, false, "The plates cannot be counted.");
        await(() -> board(player, "deadlift").get("submission").get("status").asString().equals("REJECTED"));
        assertThat(board(player, "deadlift").get("submission").get("note").asString())
                .isEqualTo("The plates cannot be counted.");
        assertThat(board(player, "deadlift").has("entry")).isFalse();
        // A video proves one thing, once.
        assertThat(submit(player, "deadlift", Ids.newId().toString(), workout, firstVideo).code())
                .isEqualTo("video_not_ready");

        String second = Ids.newId().toString();
        assertThat(submit(player, "deadlift", second, workout, secondVideo).status()).isEqualTo(200);
        await(() -> review(reviewer, second) != null);
        assertThat(review(reviewer, second).get("notes"))
                .extracting(JsonNode::asString)
                .contains("An earlier video of the player for this leaderboard was turned down.");

        // A video that waits is nobody else's to watch.
        SignedIn onlooker = api.register(newEmail());
        String videoPath = "/api/v1/leaderboards/deadlift/submissions/" + second + "/video";
        assertThat(api.get(videoPath, onlooker.accessToken()).code()).isEqualTo("video_not_found");

        // Accepted: the set is on the board.
        decide(reviewer, review(reviewer, second), true, null);
        await(() -> board(player, "deadlift").has("entry"));
        // And whoever reads the board can watch what the place rests on, once media has heard of the decision too.
        await(() -> api.get(videoPath, onlooker.accessToken()).status() == 200);
        Reply watched = api.get(videoPath, onlooker.accessToken());
        assertThat(watched.status()).isEqualTo(200);
        assertThat(watched.text("playbackUrl")).contains(secondVideo);
        assertThat(table(onlooker, "deadlift", "OPEN").get("entries").get(0).get("submissionId").asString())
                .isEqualTo(second);
        // The one that was turned down stays out of sight, and so does a video asked for on another board.
        assertThat(api.get("/api/v1/leaderboards/deadlift/submissions/" + first + "/video", onlooker.accessToken())
                        .code())
                .isEqualTo("video_not_found");
        assertThat(api.get("/api/v1/leaderboards/back-squat/submissions/" + second + "/video", onlooker.accessToken())
                        .code())
                .isEqualTo("video_not_found");
        assertThat(board(player, "deadlift").get("entry").get("value").asDouble()).isEqualTo(150);
        JsonNode table = table(player, "deadlift", "OPEN");
        assertThat(table.get("board").get("id").asString()).isEqualTo("deadlift");
        assertThat(table.get("division").asString()).isEqualTo("OPEN");
        assertThat(table.get("players").asInt()).isEqualTo(1);
        JsonNode place = table.get("entries").get(0);
        assertThat(place.get("rank").asInt()).isEqualTo(1);
        assertThat(place.get("userId").asString()).isEqualTo(player.userId());
        assertThat(place.get("username").asString()).isEqualTo(name);
        assertThat(place.get("value").asDouble()).isEqualTo(150);
        assertThat(place.get("reps").asInt()).isEqualTo(1);
        assertThat(place.get("me").asBoolean()).isTrue();
        assertThat(table.get("mine").get("rank").asInt()).isEqualTo(1);
        // The same set again is no improvement.
        String thirdVideo = uploadAndAwaitReady(player, 20);
        assertThat(submit(player, "deadlift", Ids.newId().toString(), workout, thirdVideo).code())
                .isEqualTo("not_an_improvement");

        // Somebody lifts more, and is above.
        String rivalWorkout = finish(rival, minutesAgo(30), set("deadlift", 2, 160, null));
        await(() -> board(rival, "deadlift").has("personalBest"));
        String rivalSubmission = Ids.newId().toString();
        assertThat(submit(rival, "deadlift", rivalSubmission, rivalWorkout, uploadAndAwaitReady(rival, 20)).status())
                .isEqualTo(200);
        await(() -> review(reviewer, rivalSubmission) != null);
        decide(reviewer, review(reviewer, rivalSubmission), true, null);
        await(() -> table(player, "deadlift", "OPEN").get("players").asInt() == 2);
        assertThat(ranking(player, "deadlift", "OPEN")).containsExactly(rivalName + " 160", name + " 150");
        assertThat(table(player, "deadlift", "OPEN").get("mine").get("rank").asInt()).isEqualTo(2);
        assertThat(table(rival, "deadlift", "OPEN").get("mine").get("rank").asInt()).isEqualTo(1);
        assertThat(table(rival, "deadlift", "OPEN").get("entries").get(1).get("me").asBoolean()).isFalse();

        // A better set of the player's own replaces their entry; a player has one place.
        String better = finish(player, minutesAgo(10), set("deadlift", 1, 170, null));
        await(() -> board(player, "deadlift").get("personalBest").get("value").asDouble() == 170);
        String third = Ids.newId().toString();
        assertThat(submit(player, "deadlift", third, better, thirdVideo).status()).isEqualTo(200);
        await(() -> review(reviewer, third) != null);
        assertThat(review(reviewer, third).get("notes").get(2).asString())
                .isEqualTo("The player is on this leaderboard with 150 kg.");
        decide(reviewer, review(reviewer, third), true, null);
        await(() -> ranking(player, "deadlift", "OPEN").equals(List.of(name + " 170", rivalName + " 160")));
        assertThat(table(player, "deadlift", "OPEN").get("players").asInt()).isEqualTo(2);

        // An entry stands for as long as its workout counts.
        assertThat(api.delete("/api/v1/workouts/" + better, player.accessToken()).status()).isEqualTo(204);
        await(() -> ranking(player, "deadlift", "OPEN").equals(List.of(rivalName + " 160", name + " 150")));
        assertThat(board(player, "deadlift").get("entry").get("value").asDouble()).isEqualTo(150);

        // A player a reviewer leaves out of leaderboards is on none, and hands in nothing.
        String sanction = Ids.newId().toString();
        assertThat(api.put(
                                "/api/v1/admin/sanctions/" + sanction,
                                Map.of("userId", rival.userId(), "kind", "LEADERBOARD_EXCLUSION", "reason", "Plates of foam."),
                                reviewer.accessToken())
                        .status())
                .isEqualTo(200);
        assertThat(ranking(player, "deadlift", "OPEN")).containsExactly(name + " 150");
        assertThat(table(rival, "deadlift", "OPEN").has("mine")).isFalse();
        assertThat(overview(rival).get("leftOut").asBoolean()).isTrue();
        // They still read what the others lifted, on the board and in the list of boards.
        assertThat(ranking(rival, "deadlift", "OPEN")).containsExactly(name + " 150");
        JsonNode leader = board(rival, "deadlift").get("leader");
        assertThat(leader.get("username").asString()).isEqualTo(name);
        assertThat(leader.get("value").asDouble()).isEqualTo(150);
        assertThat(leader.get("me").asBoolean()).isFalse();
        assertThat(leader.has("face")).isTrue();
        assertThat(board(player, "deadlift").get("leader").get("me").asBoolean()).isTrue();
        assertThat(submit(rival, "deadlift", Ids.newId().toString(), rivalWorkout, Ids.newId().toString()).code())
                .isEqualTo("left_out_of_leaderboards");
        // Lifted, they are back where they were.
        assertThat(api.put("/api/v1/admin/sanctions/" + sanction + "/lifting", Map.of(), reviewer.accessToken()).status())
                .isEqualTo(204);
        assertThat(ranking(player, "deadlift", "OPEN")).containsExactly(rivalName + " 160", name + " 150");
        assertThat(overview(rival).get("leftOut").asBoolean()).isFalse();
    }

    @Test
    void aLeaderboardExistsOncePerDivisionAndAHoldNeedsAVideoAsLong() {
        SignedIn reviewer = reviewer();
        String name = named(player);
        SignedIn other = api.register(newEmail());
        String otherName = named(other);

        // The player competes with the women. Saying so twice is saying so once.
        Reply chosen = api.put("/api/v1/leaderboards/division", Map.of("division", "WOMEN"), player.accessToken());
        assertThat(chosen.status()).isEqualTo(200);
        assertThat(chosen.text("division")).isEqualTo("WOMEN");
        assertThat(api.put("/api/v1/leaderboards/division", Map.of("division", "WOMEN"), player.accessToken()).status())
                .isEqualTo(200);
        assertThat(overview(player).get("division").asString()).isEqualTo("WOMEN");
        assertThat(overview(other).get("division").asString()).isEqualTo("OPEN");
        assertThat(api.put("/api/v1/leaderboards/division", Map.of("division", "MASTERS"), player.accessToken()).status())
                .isEqualTo(400);

        String hang = finish(player, minutesAgo(40), set("dead-hang", null, null, 15));
        String longHang = finish(other, minutesAgo(35), set("dead-hang", null, null, 25));
        await(() -> board(player, "dead-hang").has("personalBest") && board(other, "dead-hang").has("personalBest"));
        String shortHang = finish(other, minutesAgo(30), set("dead-hang", null, null, 18));
        await(() -> count("record_workout where status = 'STANDING' and marks is not null and id = ?::uuid", shortHang) == 1);

        // A hold of 25 seconds is not shown by a video of 20.
        String video = uploadAndAwaitReady(other, 20);
        assertThat(submit(other, "dead-hang", Ids.newId().toString(), longHang, video).code())
                .isEqualTo("video_too_short");
        String otherSubmission = Ids.newId().toString();
        assertThat(submit(other, "dead-hang", otherSubmission, shortHang, video).status()).isEqualTo(200);
        String submission = Ids.newId().toString();
        assertThat(submit(player, "dead-hang", submission, hang, uploadAndAwaitReady(player, 20)).status())
                .isEqualTo(200);

        await(() -> review(reviewer, submission) != null && review(reviewer, otherSubmission) != null);
        assertThat(review(reviewer, submission).get("summary").asString())
                .isEqualTo("A video for the Dead Hang leaderboard: 15 seconds.");
        assertThat(review(reviewer, submission).get("notes"))
                .extracting(JsonNode::asString)
                .contains("The set as the player logged it: 15 seconds.", "The player competes in the women's division.");
        assertThat(review(reviewer, otherSubmission).get("notes"))
                .extracting(JsonNode::asString)
                .doesNotContain("The player competes in the women's division.");
        decide(reviewer, review(reviewer, submission), true, null);
        decide(reviewer, review(reviewer, otherSubmission), true, null);
        await(() -> table(player, "dead-hang", "OPEN").get("players").asInt() == 2);

        // Everybody is on the open board. The women's has the players who said so.
        assertThat(ranking(player, "dead-hang", "OPEN")).containsExactly(otherName + " 18", name + " 15");
        assertThat(ranking(player, "dead-hang", "WOMEN")).containsExactly(name + " 15");
        JsonNode women = table(other, "dead-hang", "WOMEN");
        assertThat(women.get("division").asString()).isEqualTo("WOMEN");
        assertThat(women.get("players").asInt()).isEqualTo(1);
        assertThat(women.has("mine")).isFalse();
        assertThat(table(player, "dead-hang", "WOMEN").get("mine").get("rank").asInt()).isEqualTo(1);
        assertThat(table(player, "dead-hang", "OPEN").get("mine").get("rank").asInt()).isEqualTo(2);

        // A video that still waits leaves the queue when its workout is deleted.
        String longer = finish(player, minutesAgo(10), set("dead-hang", null, null, 19));
        await(() -> board(player, "dead-hang").get("personalBest").get("value").asDouble() == 19);
        String waiting = Ids.newId().toString();
        String waitingVideo = uploadAndAwaitReady(player, 20);
        assertThat(submit(player, "dead-hang", waiting, longer, waitingVideo).status()).isEqualTo(200);
        await(() -> review(reviewer, waiting) != null
                && api.get("/api/v1/media/videos/" + waitingVideo, player.accessToken())
                        .body()
                        .get("underReview")
                        .asBoolean());
        assertThat(api.delete("/api/v1/workouts/" + longer, player.accessToken()).status()).isEqualTo(204);
        await(() -> review(reviewer, waiting) == null);
        assertThat(count("record_submission where status = 'WITHDRAWN' and id = ?::uuid", waiting)).isEqualTo(1);
        // The player's last word on the board is the accepted video again, and another can be handed in.
        assertThat(board(player, "dead-hang").get("submission").get("id").asString()).isEqualTo(submission);
        await(() -> !api.get("/api/v1/media/videos/" + waitingVideo, player.accessToken())
                .body()
                .get("underReview")
                .asBoolean());

        // Back in the open division only.
        assertThat(api.put("/api/v1/leaderboards/division", Map.of("division", "OPEN"), player.accessToken())
                        .text("division"))
                .isEqualTo("OPEN");
        assertThat(ranking(player, "dead-hang", "WOMEN")).isEmpty();
        assertThat(ranking(player, "dead-hang", "OPEN")).containsExactly(otherName + " 18", name + " 15");
    }

    @Test
    void purgingAnAccountErasesItsRecords() {
        String workout = finish(player, minutesAgo(30), set("l-sit", null, null, 12));
        await(() -> board(player, "l-sit").has("personalBest"));
        assertThat(api.put("/api/v1/leaderboards/division", Map.of("division", "WOMEN"), player.accessToken()).status())
                .isEqualTo(200);
        assertThat(submit(player, "l-sit", Ids.newId().toString(), workout, uploadAndAwaitReady(player, 20)).status())
                .isEqualTo(200);
        assertThat(count("record_submission where user_id = ?::uuid", player.userId())).isEqualTo(1);

        assertThat(api.delete("/api/v1/me", player.accessToken()).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", player.userId());
        purger.purgeDue();

        await(() -> count("record_workout where user_id = ?::uuid", player.userId()) == 0
                && count("record_submission where user_id = ?::uuid", player.userId()) == 0
                && count("record_player where id = ?::uuid", player.userId()) == 0);
    }

    /** The rules a migration stored are the rules the file next to the tests says. */
    @Test
    void theRulesFileIsTheRulesInForce() throws Exception {
        RecordRules written = RecordRules.fromJson(Files.readString(Path.of("src/test/resources/records/rules.json")));

        assertThat(rulesInForce.get())
                .as("src/test/resources/records/rules.json and the newest row of record_rules differ; "
                        + "new rules need a migration, and the file has to say the same")
                .isEqualTo(written);
    }

    private static Instant minutesAgo(int minutes) {
        return Instant.now().minus(Duration.ofMinutes(minutes));
    }

    /** One set as the app sends it: reps and a weight, reps alone, or seconds. */
    private Map<String, Object> set(String slug, Integer reps, Integer weightKg, Integer seconds) {
        Map<String, Object> set = new HashMap<>();
        set.put("exerciseId", exercises.get(slug));
        if (reps != null) {
            set.put("reps", reps);
        }
        if (weightKg != null) {
            set.put("weightKg", weightKg);
        }
        if (seconds != null) {
            set.put("durationSeconds", seconds);
        }
        return set;
    }

    /**
     * Stores a workout of this player that ended at {@code finishedAt} and was logged as it
     * happened, its sets two minutes apart, and returns its id.
     */
    @SafeVarargs
    private String finish(SignedIn user, Instant finishedAt, Map<String, Object>... sets) {
        Instant startedAt = finishedAt.minus(Duration.ofMinutes(sets.length * 2L + 2));
        List<Map<String, Object>> timed = new ArrayList<>();
        for (int i = 0; i < sets.length; i++) {
            Map<String, Object> set = new HashMap<>(sets[i]);
            set.put("id", Ids.newId().toString());
            set.put("performedAt", startedAt.plusSeconds((i + 1) * 120L).toString());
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

    /** A workout of one bench press set, as training would report it. */
    private WorkoutFinished finished(UUID workoutId, UUID userId, int weightKg, Instant finishedAt) {
        LoggedSet set = new LoggedSet(
                UUID.fromString(exercises.get("bench-press")),
                "Bench Press",
                ExerciseKind.WEIGHTS,
                Skill.PUSH,
                1,
                BigDecimal.valueOf(weightKg),
                null,
                finishedAt);
        return new WorkoutFinished(
                workoutId, userId, finishedAt.minus(Duration.ofMinutes(5)), finishedAt, finishedAt, List.of(set));
    }

    /** The same workout as integrity would report it. Records take nothing from its sets. */
    private static WorkoutAssessed assessed(UUID workoutId, UUID userId, boolean held, Logging logging, Instant at) {
        return new WorkoutAssessed(workoutId, userId, at, logging, held, List.of());
    }

    /** Gives the player a name to be listed under, and returns it. */
    private String named(SignedIn user) {
        String name = "lifter_" + UUID.randomUUID().toString().substring(0, 8);
        assertThat(api.patch("/api/v1/me", Map.of("username", name), user.accessToken()).status())
                .isEqualTo(200);
        return name;
    }

    private JsonNode records(SignedIn user) {
        Reply records = api.get("/api/v1/records", user.accessToken());
        assertThat(records.status()).isEqualTo(200);
        return records.body();
    }

    /** The player's record in an exercise by one measure, or null when they have none. */
    private JsonNode record(SignedIn user, String slug, String measure) {
        for (JsonNode exercise : records(user)) {
            if (exercise.get("exerciseId").asString().equals(exercises.get(slug))) {
                for (JsonNode record : exercise.get("records")) {
                    if (record.get("measure").asString().equals(measure)) {
                        return record;
                    }
                }
            }
        }
        return null;
    }

    private JsonNode recordsOf(SignedIn user, String workoutId) {
        Reply records = api.get("/api/v1/records/workouts/" + workoutId, user.accessToken());
        assertThat(records.status()).isEqualTo(200);
        return records.body();
    }

    private Reply history(SignedIn user, String slug) {
        return api.get("/api/v1/records/exercises/" + exercises.get(slug) + "/history", user.accessToken());
    }

    private void givePlus(SignedIn user) {
        Reply given = api.put(
                "/api/v1/admin/memberships/" + user.userId(),
                // The smallest of the tiers has the history already.
                Map.of("tier", "LITE", "until", Instant.now().plus(Duration.ofDays(30)).toString()),
                reviewer().accessToken());
        assertThat(given.status()).isEqualTo(200);
    }

    private JsonNode overview(SignedIn user) {
        Reply overview = api.get("/api/v1/leaderboards", user.accessToken());
        assertThat(overview.status()).isEqualTo(200);
        return overview.body();
    }

    /** One board as the player stands on it. */
    private JsonNode board(SignedIn user, String boardId) {
        for (JsonNode board : overview(user).get("boards")) {
            if (board.get("id").asString().equals(boardId)) {
                return board;
            }
        }
        throw new AssertionError("no board " + boardId);
    }

    private JsonNode table(SignedIn user, String boardId, String division) {
        Reply table = api.get("/api/v1/leaderboards/" + boardId + "?division=" + division, user.accessToken());
        assertThat(table.status()).isEqualTo(200);
        return table.body();
    }

    /** The places of a board from the top, each as {@code name value}. */
    private List<String> ranking(SignedIn user, String boardId, String division) {
        List<String> places = new ArrayList<>();
        for (JsonNode entry : table(user, boardId, division).get("entries")) {
            assertThat(entry.get("rank").asInt()).isEqualTo(places.size() + 1);
            places.add(entry.get("username").asString() + " " + entry.get("value").asInt());
        }
        return places;
    }

    private Reply submit(SignedIn user, String boardId, String submissionId, String workoutId, String videoId) {
        return api.put(
                "/api/v1/leaderboards/" + boardId + "/submissions/" + submissionId,
                Map.of("workoutId", workoutId, "videoId", videoId),
                user.accessToken());
    }

    /** Uploads a test video of one part and this length as the player and waits for its check. Returns its id. */
    private String uploadAndAwaitReady(SignedIn user, int seconds) {
        byte[] file = new byte[400];
        Arrays.fill(file, (byte) '.');
        byte[] header = ScriptedVideoInspector.header(seconds).getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(header, 0, file, 0, header.length);

        String id = Ids.newId().toString();
        Reply started = api.put(
                "/api/v1/media/videos/" + id,
                Map.of("source", "CAMERA", "contentType", "video/mp4", "sizeBytes", file.length),
                user.accessToken());
        assertThat(started.status()).isEqualTo(200);
        assertThat(put(started.body().get("parts").get(0).get("url").asString(), file)).isEqualTo(200);
        assertThat(api.post("/api/v1/media/videos/" + id + "/completion", null, user.accessToken()).status())
                .isEqualTo(200);
        await(() -> jdbc.queryForObject("select status from video where id = ?::uuid", String.class, id)
                .equals("READY"));
        return id;
    }

    private int put(String url, byte[] body) {
        try {
            return http.send(
                            HttpRequest.newBuilder(URI.create(url))
                                    .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
                                    .build(),
                            HttpResponse.BodyHandlers.discarding())
                    .statusCode();
        } catch (IOException e) {
            throw new AssertionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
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

    private void decide(SignedIn reviewer, JsonNode review, boolean approved, String note) {
        Map<String, Object> decision = note == null ? Map.of("approved", approved) : Map.of("approved", approved, "note", note);
        assertThat(api.put(
                                "/api/v1/admin/reviews/" + review.get("id").asString() + "/decision",
                                decision,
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

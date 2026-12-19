package com.heroweight.training;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.training.workout.WorkoutService;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/** The exercise catalog, planned workouts, and logging a workout the way the phone does. */
@ApiIntegrationTest
class TrainingApiTests {

    private static final Instant START = Instant.parse("2026-11-28T17:00:00Z");

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AccountPurger purger;

    @Autowired
    WorkoutService workoutService;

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
    void theCatalogListsExercisesOfEveryKindToSignedInUsersOnly() {
        Reply catalog = api.get("/api/v1/exercises", player.accessToken());

        assertThat(catalog.status()).isEqualTo(200);
        assertThat(catalog.body())
                .extracting(exercise -> exercise.get("name").asString())
                .contains("Bench Press", "Pull-Up", "Plank")
                .isSortedAccordingTo(String.CASE_INSENSITIVE_ORDER);
        assertThat(kindOf(catalog, "bench-press")).isEqualTo("WEIGHTS");
        assertThat(kindOf(catalog, "pull-up")).isEqualTo("BODYWEIGHT");
        assertThat(kindOf(catalog, "plank")).isEqualTo("HOLD");
        JsonNode bench = find(catalog, "bench-press");
        assertThat(bench.get("muscleGroup").asString()).isEqualTo("CHEST");
        assertThat(bench.get("equipment").asString()).isEqualTo("BARBELL");
        // Every exercise trains one skill, which is not always the one its muscle group suggests.
        assertThat(bench.get("skill").asString()).isEqualTo("PUSH");
        assertThat(find(catalog, "barbell-curl").get("skill").asString()).isEqualTo("PULL");
        assertThat(find(catalog, "kettlebell-swing").get("skill").asString()).isEqualTo("LEGS");
        assertThat(catalog.body()).allSatisfy(exercise -> assertThat(exercise.has("skill")).isTrue());
        assertThat(bench.get("retired").asBoolean()).isFalse();
        // And every exercise says how much one set of it can be.
        assertThat(bench.get("maxWeightKg").decimalValue()).isEqualByComparingTo("450");
        assertThat(bench.get("maxReps").asInt()).isEqualTo(200);
        assertThat(bench.has("maxSeconds")).isFalse();
        JsonNode plank = find(catalog, "plank");
        assertThat(plank.get("maxSeconds").asInt()).isEqualTo(14_400);
        assertThat(plank.has("maxReps")).isFalse();
        assertThat(catalog.body()).allSatisfy(exercise -> assertThat(exercise.has("maxWeightKg")).isTrue());

        assertThat(api.get("/api/v1/exercises", null).status()).isEqualTo(401);
    }

    @Test
    void aPlanIsSavedUnderThePhonesIdAndSavingItAgainReplacesIt() {
        String id = Ids.newId().toString();
        Map<String, Object> pushDay = Map.of(
                "name", "  Push day ",
                "exercises",
                        List.of(
                                Map.of("exerciseId", exercises.get("bench-press"), "targetSets", 3, "targetReps", 8),
                                Map.of("exerciseId", exercises.get("plank"), "targetSets", 2, "targetSeconds", 60)));

        Reply saved = api.put("/api/v1/workout-plans/" + id, pushDay, player.accessToken());
        assertThat(saved.status()).isEqualTo(200);
        assertThat(saved.text("id")).isEqualTo(id);
        assertThat(saved.text("name")).isEqualTo("Push day");

        // The phone did not hear back and sends it again: still one plan.
        assertThat(api.put("/api/v1/workout-plans/" + id, pushDay, player.accessToken()).status())
                .isEqualTo(200);
        Reply listed = api.get("/api/v1/workout-plans", player.accessToken());
        assertThat(listed.body()).hasSize(1);
        JsonNode plan = listed.body().get(0);
        assertThat(plan.get("exercises")).hasSize(2);
        assertThat(plan.get("exercises").get(0).get("exerciseId").asString()).isEqualTo(exercises.get("bench-press"));
        assertThat(plan.get("exercises").get(0).get("targetReps").asInt()).isEqualTo(8);
        assertThat(plan.get("exercises").get(0).has("targetSeconds")).isFalse();
        assertThat(plan.get("exercises").get(1).get("targetSeconds").asInt()).isEqualTo(60);

        Map<String, Object> shorter = Map.of(
                "name", "Push",
                "exercises", List.of(Map.of("exerciseId", exercises.get("plank"), "targetSets", 1)));
        assertThat(api.put("/api/v1/workout-plans/" + id, shorter, player.accessToken()).status())
                .isEqualTo(200);
        plan = api.get("/api/v1/workout-plans", player.accessToken()).body().get(0);
        assertThat(plan.get("name").asString()).isEqualTo("Push");
        assertThat(plan.get("exercises")).hasSize(1);

        // Someone else cannot read it, and cannot take its id.
        SignedIn other = api.register(newEmail());
        assertThat(api.get("/api/v1/workout-plans", other.accessToken()).body()).isEmpty();
        Reply taken = api.put("/api/v1/workout-plans/" + id, shorter, other.accessToken());
        assertThat(taken.status()).isEqualTo(409);
        assertThat(taken.code()).isEqualTo("id_in_use");
        assertThat(api.delete("/api/v1/workout-plans/" + id, other.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.get("/api/v1/workout-plans", player.accessToken()).body()).hasSize(1);

        assertThat(api.delete("/api/v1/workout-plans/" + id, player.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.delete("/api/v1/workout-plans/" + id, player.accessToken()).status())
                .isEqualTo(204);
        assertThat(api.get("/api/v1/workout-plans", player.accessToken()).body()).isEmpty();
    }

    @Test
    void aPlanThatDoesNotFitTheCatalogIsRefused() {
        String path = "/api/v1/workout-plans/" + Ids.newId();

        Reply unknown = api.put(
                path,
                Map.of("name", "Mystery", "exercises", List.of(Map.of("exerciseId", Ids.newId(), "targetSets", 3))),
                player.accessToken());
        assertThat(unknown.status()).isEqualTo(400);
        assertThat(unknown.code()).isEqualTo("unknown_exercise");

        Reply repsForAHold = api.put(
                path,
                Map.of(
                        "name", "Core",
                        "exercises",
                                List.of(Map.of("exerciseId", exercises.get("plank"), "targetSets", 3, "targetReps", 10))),
                player.accessToken());
        assertThat(repsForAHold.status()).isEqualTo(400);
        assertThat(repsForAHold.code()).isEqualTo("invalid_plan");

        Reply nameless = api.put(path, Map.of("name", " ", "exercises", List.of()), player.accessToken());
        assertThat(nameless.status()).isEqualTo(400);
        assertThat(nameless.code()).isEqualTo("validation_failed");
        assertThat(nameless.text("requestId")).isNotBlank();

        assertThat(api.get("/api/v1/workout-plans", player.accessToken()).body()).isEmpty();
    }

    @Test
    void aWorkoutIsStoredSetBySetAndIsFinalOnceFinished() {
        String id = Ids.newId().toString();
        String path = "/api/v1/workouts/" + id;
        Map<String, Object> first = benchSet(60, 10, START.plusSeconds(120));
        Map<String, Object> second = benchSet(62.5, 8, START.plusSeconds(300));
        Map<String, Object> hold = Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get("plank"),
                "durationSeconds", 45,
                "performedAt", START.plusSeconds(500).toString());

        // The phone sends the whole workout each time a set is logged.
        assertThat(api.put(path, workout(null, first), player.accessToken()).status())
                .isEqualTo(200);
        var firstReceived = receivedAt(first);
        Reply three = api.put(path, workout(null, first, second, hold), player.accessToken());
        assertThat(three.status()).isEqualTo(200);
        assertThat(three.body().get("setCount").asInt()).isEqualTo(3);
        assertThat(three.body().get("volumeKg").decimalValue()).isEqualByComparingTo("1100");
        assertThat(three.body().has("finishedAt")).isFalse();
        // A set keeps the moment it first arrived, however often it is sent again.
        assertThat(receivedAt(first)).isEqualTo(firstReceived);

        // A workout that is still going on is not history yet.
        assertThat(api.get("/api/v1/workouts", player.accessToken()).body().get("items"))
                .isEmpty();

        // The player removes the first set, then finishes.
        Instant end = START.plusSeconds(1800);
        Reply finished = api.put(path, workout(end, second, hold), player.accessToken());
        assertThat(finished.status()).isEqualTo(200);
        assertThat(finished.text("finishedAt")).isEqualTo(end.toString());
        assertThat(finished.body().get("sets"))
                .extracting(set -> set.get("id").asString())
                .containsExactly((String) second.get("id"), (String) hold.get("id"));
        assertThat(finished.body().get("volumeKg").decimalValue()).isEqualByComparingTo("500");

        // Finished is final: a repeat, or a different story, gets the stored workout back.
        Reply repeated = api.put(path, workout(end, second, hold), player.accessToken());
        assertThat(repeated.status()).isEqualTo(200);
        Reply rewritten = api.put(path, workout(end.plusSeconds(60), first), player.accessToken());
        assertThat(rewritten.status()).isEqualTo(200);
        assertThat(rewritten.body()).isEqualTo(finished.body());

        Reply fetched = api.get(path, player.accessToken());
        assertThat(fetched.body()).isEqualTo(finished.body());
        JsonNode history = api.get("/api/v1/workouts", player.accessToken()).body();
        assertThat(history.get("items")).hasSize(1);
        assertThat(history.get("items").get(0).get("id").asString()).isEqualTo(id);
        assertThat(history.get("items").get(0).get("setCount").asInt()).isEqualTo(2);
        assertThat(history.has("nextCursor")).isFalse();

        // It is nobody else's business, and its ids are taken.
        SignedIn other = api.register(newEmail());
        assertThat(api.get(path, other.accessToken()).status()).isEqualTo(404);
        assertThat(api.get("/api/v1/workouts", other.accessToken()).body().get("items"))
                .isEmpty();
        assertThat(api.put(path, workout(null), other.accessToken()).code()).isEqualTo("id_in_use");
        Reply stolenSet = api.put("/api/v1/workouts/" + Ids.newId(), workout(null, second), other.accessToken());
        assertThat(stolenSet.status()).isEqualTo(409);
        assertThat(stolenSet.code()).isEqualTo("id_in_use");
    }

    @Test
    void setsMustFitTheirExerciseAndAFinishedWorkoutMustHoldUp() {
        String path = "/api/v1/workouts/" + Ids.newId();
        Map<String, Object> noWeight = Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get("bench-press"),
                "reps", 10,
                "performedAt", START.toString());
        Map<String, Object> pullUps = Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get("pull-up"),
                "reps", 6,
                "performedAt", START.toString());

        Reply invalid = api.put(path, workout(null, noWeight), player.accessToken());
        assertThat(invalid.status()).isEqualTo(400);
        assertThat(invalid.code()).isEqualTo("invalid_set");
        assertThat(invalid.text("detail")).contains("Bench Press");

        Map<String, Object> absurd = new HashMap<>(benchSet(60, 10, START));
        absurd.put("reps", 100000);
        Reply outOfRange = api.put(path, workout(null, absurd), player.accessToken());
        assertThat(outOfRange.status()).isEqualTo(400);
        assertThat(outOfRange.code()).isEqualTo("validation_failed");

        Reply empty = api.put(path, workout(START.plusSeconds(60)), player.accessToken());
        assertThat(empty.status()).isEqualTo(400);
        assertThat(empty.code()).isEqualTo("empty_workout");

        Reply backwards = api.put(path, workout(START.minusSeconds(60), pullUps), player.accessToken());
        assertThat(backwards.status()).isEqualTo(400);
        assertThat(backwards.code()).isEqualTo("invalid_times");

        // Bodyweight reps need no weight, and count for no volume.
        Reply fine = api.put(path, workout(START.plusSeconds(60), pullUps), player.accessToken());
        assertThat(fine.status()).isEqualTo(200);
        assertThat(fine.body().get("volumeKg").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    void aSetBeyondWhatItsExerciseAllowsIsRefused() {
        String path = "/api/v1/workouts/" + Ids.newId();

        Reply tooHeavy = api.put(path, workout(null, benchSet(450.5, 1, START)), player.accessToken());
        assertThat(tooHeavy.status()).isEqualTo(400);
        assertThat(tooHeavy.code()).isEqualTo("out_of_bounds");
        assertThat(tooHeavy.text("detail")).isEqualTo("A set of Bench Press cannot be more than 450 kg.");

        Reply tooMany = api.put(path, workout(null, benchSet(20, 201, START)), player.accessToken());
        assertThat(tooMany.code()).isEqualTo("out_of_bounds");
        assertThat(tooMany.text("detail")).contains("200 reps");

        Map<String, Object> plank = new HashMap<>(Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get("plank"),
                "durationSeconds", 14_401,
                "performedAt", START.toString()));
        Reply tooLong = api.put(path, workout(null, plank), player.accessToken());
        assertThat(tooLong.code()).isEqualTo("out_of_bounds");
        assertThat(tooLong.text("detail")).contains("14400 seconds");

        // The weight added to a hold has its bound too.
        plank.put("durationSeconds", 60);
        plank.put("weightKg", 251);
        assertThat(api.put(path, workout(null, plank), player.accessToken()).code()).isEqualTo("out_of_bounds");

        // Right at the bounds is fine. Nothing of the refused writes was stored.
        plank.put("durationSeconds", 14_400);
        plank.put("weightKg", 250);
        Reply atTheBounds =
                api.put(path, workout(null, benchSet(450, 200, START), plank), player.accessToken());
        assertThat(atTheBounds.status()).isEqualTo(200);
        assertThat(atTheBounds.body().get("setCount").asInt()).isEqualTo(2);
    }

    @Test
    void anUnfinishedWorkoutCanBeDiscardedAnyNumberOfTimes() {
        String path = "/api/v1/workouts/" + Ids.newId();
        api.put(path, workout(null, benchSet(40, 12, START)), player.accessToken());

        assertThat(api.delete(path, player.accessToken()).status()).isEqualTo(204);
        assertThat(api.delete(path, player.accessToken()).status()).isEqualTo(204);

        assertThat(api.get(path, player.accessToken()).status()).isEqualTo(404);
        assertThat(count("workout_set s join workout w on w.id = s.workout_id where w.user_id = ?::uuid"))
                .isZero();
    }

    @Test
    void aFinishedWorkoutCanBeDeletedByItsOwnerOnly() {
        String path = "/api/v1/workouts/" + Ids.newId();
        api.put(path, workout(START.plusSeconds(600), benchSet(40, 12, START)), player.accessToken());

        // To anyone else the workout does not exist, so there is nothing for them to delete.
        SignedIn other = api.register(newEmail());
        assertThat(api.delete(path, other.accessToken()).status()).isEqualTo(204);
        assertThat(api.get(path, player.accessToken()).status()).isEqualTo(200);

        assertThat(api.delete(path, player.accessToken()).status()).isEqualTo(204);
        assertThat(api.delete(path, player.accessToken()).status()).isEqualTo(204);

        assertThat(api.get(path, player.accessToken()).status()).isEqualTo(404);
        assertThat(api.get("/api/v1/workouts", player.accessToken()).body().get("items"))
                .isEmpty();
        assertThat(count("workout_set s join workout w on w.id = s.workout_id where w.user_id = ?::uuid"))
                .isZero();
    }

    @Test
    void historyComesNewestFirstInPages() {
        List<String> ids = new ArrayList<>();
        for (int day = 0; day < 5; day++) {
            String id = Ids.newId().toString();
            ids.add(id);
            Instant start = START.plus(Duration.ofDays(day));
            Map<String, Object> body = new HashMap<>(workout(start.plusSeconds(3600), benchSet(50, 5, start)));
            body.put("startedAt", start.toString());
            body.put("name", "Day " + day);
            assertThat(api.put("/api/v1/workouts/" + id, body, player.accessToken()).status())
                    .isEqualTo(200);
        }

        JsonNode firstPage =
                api.get("/api/v1/workouts?limit=2", player.accessToken()).body();
        assertThat(firstPage.get("items"))
                .extracting(item -> item.get("id").asString())
                .containsExactly(ids.get(4), ids.get(3));
        assertThat(firstPage.get("items").get(0).get("name").asString()).isEqualTo("Day 4");

        JsonNode secondPage = api.get(
                        "/api/v1/workouts?limit=2&cursor=" + firstPage.get("nextCursor").asString(), player.accessToken())
                .body();
        assertThat(secondPage.get("items"))
                .extracting(item -> item.get("id").asString())
                .containsExactly(ids.get(2), ids.get(1));

        JsonNode lastPage = api.get(
                        "/api/v1/workouts?limit=2&cursor=" + secondPage.get("nextCursor").asString(), player.accessToken())
                .body();
        assertThat(lastPage.get("items")).extracting(item -> item.get("id").asString()).containsExactly(ids.get(0));
        assertThat(lastPage.has("nextCursor")).isFalse();

        Reply nonsense = api.get("/api/v1/workouts?cursor=nonsense", player.accessToken());
        assertThat(nonsense.status()).isEqualTo(400);
        assertThat(nonsense.code()).isEqualTo("invalid_cursor");
    }

    @Test
    void everyExerciseComesWithTheSetsOfTheLastFinishedWorkoutThatHadIt() {
        Map<String, Object> plank = Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get("plank"),
                "durationSeconds", 60,
                "performedAt", START.toString());
        String older = save(workout(
                START.plus(Duration.ofHours(1)), benchSet(50, 10, START), plank));
        String newer = save(workout(
                START.plus(Duration.ofDays(2)),
                benchSet(60, 8, START.plus(Duration.ofDays(1))),
                benchSet(57.5, 10, START.plus(Duration.ofDays(1)))));
        // One that is still being logged is not the last time yet.
        save(workout(null, benchSet(80, 1, START.plus(Duration.ofDays(3)))));

        Reply last = api.get("/api/v1/workouts/last-sets", player.accessToken());
        assertThat(last.status()).isEqualTo(200);
        assertThat(last.body()).hasSize(2);
        JsonNode bench = lastSetsOf(last, "bench-press");
        assertThat(bench).hasSize(2);
        assertThat(bench.get(0).get("weightKg").decimalValue()).isEqualByComparingTo("60");
        assertThat(bench.get(0).get("reps").asInt()).isEqualTo(8);
        assertThat(bench.get(1).get("weightKg").decimalValue()).isEqualByComparingTo("57.5");
        // The plank was not part of the newer workout, so it comes from the older one.
        JsonNode held = lastSetsOf(last, "plank");
        assertThat(held).hasSize(1);
        assertThat(held.get(0).get("durationSeconds").asInt()).isEqualTo(60);
        assertThat(held.get(0).has("reps")).isFalse();

        // A deleted workout never happened, and nobody sees another player's.
        api.delete("/api/v1/workouts/" + newer, player.accessToken());
        bench = lastSetsOf(api.get("/api/v1/workouts/last-sets", player.accessToken()), "bench-press");
        assertThat(bench).hasSize(1);
        assertThat(bench.get(0).get("weightKg").decimalValue()).isEqualByComparingTo("50");
        api.delete("/api/v1/workouts/" + older, player.accessToken());
        assertThat(api.get("/api/v1/workouts/last-sets", player.accessToken()).body()).isEmpty();
        SignedIn other = api.register(newEmail());
        assertThat(api.get("/api/v1/workouts/last-sets", other.accessToken()).body()).isEmpty();
        assertThat(api.get("/api/v1/workouts/last-sets", null).status()).isEqualTo(401);
    }

    /** Stores a workout under a new id, and returns the id. */
    private String save(Map<String, Object> workout) {
        String id = Ids.newId().toString();
        assertThat(api.put("/api/v1/workouts/" + id, workout, player.accessToken()).status())
                .isEqualTo(200);
        return id;
    }

    private JsonNode lastSetsOf(Reply last, String slug) {
        for (JsonNode exercise : last.body()) {
            if (exercise.get("exerciseId").asString().equals(exercises.get(slug))) {
                return exercise.get("sets");
            }
        }
        throw new AssertionError("no last sets of " + slug);
    }

    @Test
    void workoutsLeftUnfinishedForTooLongAreRemoved() {
        String stale = Ids.newId().toString();
        String recent = Ids.newId().toString();
        String done = Ids.newId().toString();
        api.put("/api/v1/workouts/" + stale, workout(null, benchSet(40, 12, START)), player.accessToken());
        api.put("/api/v1/workouts/" + recent, workout(null, benchSet(40, 12, START)), player.accessToken());
        api.put("/api/v1/workouts/" + done, workout(START.plusSeconds(600), benchSet(40, 12, START)), player.accessToken());
        jdbc.update(
                "update workout set updated_at = now() - interval '30 days' where id in (?::uuid, ?::uuid)", stale, done);

        assertThat(workoutService.removeAbandoned()).isEqualTo(1);

        assertThat(api.get("/api/v1/workouts/" + stale, player.accessToken()).status())
                .isEqualTo(404);
        assertThat(api.get("/api/v1/workouts/" + recent, player.accessToken()).status())
                .isEqualTo(200);
        assertThat(api.get("/api/v1/workouts/" + done, player.accessToken()).status())
                .isEqualTo(200);
    }

    @Test
    void purgingAnAccountErasesItsTrainingData() {
        SignedIn bystander = api.register(newEmail());
        for (SignedIn user : List.of(player, bystander)) {
            api.put(
                    "/api/v1/workouts/" + Ids.newId(),
                    workout(START.plusSeconds(600), benchSet(40, 12, START)),
                    user.accessToken());
            api.put(
                    "/api/v1/workout-plans/" + Ids.newId(),
                    Map.of(
                            "name", "Push",
                            "exercises", List.of(Map.of("exerciseId", exercises.get("bench-press"), "targetSets", 3))),
                    user.accessToken());
        }
        assertThat(count("workout where user_id = ?::uuid")).isEqualTo(1);

        assertThat(api.delete("/api/v1/me", player.accessToken()).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", player.userId());
        purger.purgeDue();

        // Training hears about the purge through the outbox, a moment after the account is gone.
        await(() -> count("workout where user_id = ?::uuid") == 0 && count("workout_plan where user_id = ?::uuid") == 0);
        assertThat(count("workout_set s join workout w on w.id = s.workout_id where w.user_id = ?::uuid"))
                .isZero();
        await(() -> jdbc.queryForObject("select count(*) from event_publication", Integer.class) == 0);

        // Nobody else lost anything.
        assertThat(api.get("/api/v1/workouts", bystander.accessToken()).body().get("items"))
                .hasSize(1);
        assertThat(api.get("/api/v1/workout-plans", bystander.accessToken()).body()).hasSize(1);
    }

    /** A request body for a workout that started at {@link #START}, with these sets. */
    private static Map<String, Object> workout(Instant finishedAt, Map<?, ?>... sets) {
        Map<String, Object> body = new HashMap<>();
        body.put("startedAt", START.toString());
        if (finishedAt != null) {
            body.put("finishedAt", finishedAt.toString());
        }
        body.put("sets", List.of(sets));
        return body;
    }

    private Map<String, Object> benchSet(double weightKg, int reps, Instant performedAt) {
        return Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get("bench-press"),
                "reps", reps,
                "weightKg", weightKg,
                "performedAt", performedAt.toString());
    }

    private java.time.OffsetDateTime receivedAt(Map<String, Object> set) {
        return jdbc.queryForObject(
                "select received_at from workout_set where id = ?::uuid", java.time.OffsetDateTime.class, set.get("id"));
    }

    /** Rows of the first signed-in player in {@code tableAndWhere}, which has one {@code ?} for their id. */
    private int count(String tableAndWhere) {
        return jdbc.queryForObject("select count(*) from " + tableAndWhere, Integer.class, player.userId());
    }

    private static JsonNode find(Reply catalog, String slug) {
        for (JsonNode exercise : catalog.body()) {
            if (exercise.get("slug").asString().equals(slug)) {
                return exercise;
            }
        }
        throw new AssertionError("no exercise " + slug);
    }

    private static String kindOf(Reply catalog, String slug) {
        return find(catalog, slug).get("kind").asString();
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

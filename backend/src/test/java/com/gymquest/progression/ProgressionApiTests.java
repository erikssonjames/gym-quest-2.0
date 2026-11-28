package com.gymquest.progression;

import static com.gymquest.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.gymquest.ApiIntegrationTest;
import com.gymquest.identity.account.AccountPurger;
import com.gymquest.platform.Ids;
import com.gymquest.platform.jobs.FailedEventsJob;
import com.gymquest.progression.ledger.Ledger;
import com.gymquest.progression.rules.Rules;
import com.gymquest.progression.rules.RulesInForce;
import com.gymquest.support.RecordingMailer;
import com.gymquest.support.TestApi;
import com.gymquest.support.TestApi.Reply;
import com.gymquest.support.TestApi.SignedIn;
import com.gymquest.training.ExerciseKind;
import com.gymquest.training.LoggedSet;
import com.gymquest.training.Skill;
import com.gymquest.training.WorkoutFinished;
import java.nio.file.Files;
import java.nio.file.Path;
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

/** XP, levels and ranks: a finished workout is paid, a deleted one is taken back, and neither twice. */
@ApiIntegrationTest
class ProgressionApiTests {

    private static final Instant START = Instant.parse("2026-11-28T17:00:00Z");
    private static final Instant END = START.plusSeconds(3600);

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AccountPurger purger;

    @Autowired
    Ledger ledger;

    @Autowired
    RulesInForce rulesInForce;

    @Autowired
    FailedEventsJob failedEventsJob;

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
    void aNewPlayerStartsAtLevelOneEverywhere() {
        Reply reply = api.get("/api/v1/progression", player.accessToken());

        assertThat(reply.status()).isEqualTo(200);
        JsonNode progression = reply.body();
        assertThat(progression.get("level").asInt()).isEqualTo(1);
        assertThat(progression.get("totalXp").asLong()).isZero();
        assertThat(progression.get("xpIntoLevel").asLong()).isZero();
        assertThat(progression.get("xpForLevel").asLong()).isEqualTo(368);
        assertThat(progression.get("rank").get("id").asString()).isEqualTo("novice");
        assertThat(progression.get("rank").get("name").asString()).isEqualTo("Novice");
        assertThat(progression.get("nextRank").get("id").asString()).isEqualTo("bronze");
        assertThat(progression.get("nextRank").get("level").asInt()).isEqualTo(10);
        assertThat(progression.get("totalLevel").asInt()).isEqualTo(4);
        assertThat(progression.get("skills"))
                .extracting(skill -> skill.get("skill").asString())
                .containsExactly("PUSH", "PULL", "LEGS", "CORE");
        assertThat(progression.get("skills")).allSatisfy(skill -> {
            assertThat(skill.get("level").asInt()).isEqualTo(1);
            assertThat(skill.get("xp").asLong()).isZero();
            assertThat(skill.get("xpForLevel").asLong()).isEqualTo(123);
        });

        assertThat(api.get("/api/v1/progression", null).status()).isEqualTo(401);
    }

    @Test
    void aFinishedWorkoutPaysXpInTheSkillsItTrained() {
        String id = Ids.newId().toString();
        String path = "/api/v1/workouts/" + id;
        List<Map<String, Object>> sets = List.of(
                reps("bench-press", 10), reps("bench-press", 8), reps("bench-press", 6), // 300 in Push
                reps("pull-up", 6), reps("pull-up", 3), // 100 + 50 in Pull
                hold("plank", 15)); // 50 in Core

        // Nothing is paid while the workout is still going on.
        api.put(path, workout(null, sets), player.accessToken());
        assertThat(count("xp_event where user_id = ?::uuid")).isZero();

        assertThat(api.put(path, workout(END, sets), player.accessToken()).status()).isEqualTo(200);
        // The payout follows the workout through the outbox, a moment later.
        await(() -> totalXp(player) == 500);

        JsonNode progression = api.get("/api/v1/progression", player.accessToken()).body();
        assertThat(progression.get("level").asInt()).isEqualTo(2);
        assertThat(progression.get("xpIntoLevel").asLong()).isEqualTo(500 - 368);
        assertThat(progression.get("xpForLevel").asLong()).isEqualTo(754 - 368);
        assertThat(progression.get("rank").get("id").asString()).isEqualTo("novice");
        assertThat(skill(progression, "PUSH").get("xp").asLong()).isEqualTo(300);
        assertThat(skill(progression, "PUSH").get("level").asInt()).isEqualTo(3);
        assertThat(skill(progression, "PUSH").get("xpIntoLevel").asLong()).isEqualTo(300 - 253);
        assertThat(skill(progression, "PULL").get("xp").asLong()).isEqualTo(150);
        assertThat(skill(progression, "PULL").get("level").asInt()).isEqualTo(2);
        assertThat(skill(progression, "CORE").get("xp").asLong()).isEqualTo(50);
        assertThat(skill(progression, "LEGS").get("xp").asLong()).isZero();
        assertThat(progression.get("totalLevel").asInt()).isEqualTo(3 + 2 + 1 + 1);

        // The ledger explains every XP of it, and names the rules that set the amounts.
        assertThat(count("xp_event where user_id = ?::uuid and kind = 'AWARD' and source_type = 'WORKOUT'"))
                .isEqualTo(3);
        assertThat(jdbc.queryForObject(
                        "select sum(amount) from xp_event where source_id = ?::uuid and rules_version = 1", Long.class, id))
                .isEqualTo(500);

        // The phone repeats its write. The workout is not paid again.
        api.put(path, workout(END, sets), player.accessToken());
        JsonNode paid = api.get("/api/v1/progression/workouts?workoutId=" + id, player.accessToken()).body();
        assertThat(paid).hasSize(1);
        assertThat(paid.get(0).get("workoutId").asString()).isEqualTo(id);
        assertThat(paid.get(0).get("xp").asLong()).isEqualTo(500);
        assertThat(paid.get(0).get("skills"))
                .extracting(entry -> entry.get("skill").asString() + " " + entry.get("xp").asLong())
                .containsExactly("PUSH 300", "PULL 150", "CORE 50");
        assertThat(totalXp(player)).isEqualTo(500);

        // What a workout paid is its owner's to see.
        SignedIn other = api.register(newEmail());
        assertThat(api.get("/api/v1/progression/workouts?workoutId=" + id, other.accessToken()).body())
                .isEmpty();
        assertThat(totalXp(other)).isZero();
    }

    @Test
    void aWorkoutIsPaidOnceHoweverOftenItsEventArrives() {
        UUID userId = UUID.fromString(player.userId());
        WorkoutFinished finished = new WorkoutFinished(
                Ids.newId(),
                userId,
                END,
                List.of(new LoggedSet(Ids.newId(), ExerciseKind.WEIGHTS, Skill.LEGS, 8, null, null)));

        ledger.payWorkout(finished);
        ledger.payWorkout(finished);

        assertThat(totalXp(player)).isEqualTo(100);
        assertThat(count("xp_event where user_id = ?::uuid")).isEqualTo(1);
    }

    @Test
    void deletingAFinishedWorkoutTakesItsXpBack() {
        String kept = finishWorkout(reps("back-squat", 8), reps("back-squat", 8), reps("back-squat", 8), reps("back-squat", 8));
        String deleted = finishWorkout(reps("bench-press", 8), reps("barbell-row", 8));
        await(() -> totalXp(player) == 600);
        assertThat(api.get("/api/v1/progression", player.accessToken()).body().get("level").asInt())
                .isEqualTo(2);

        assertThat(api.delete("/api/v1/workouts/" + deleted, player.accessToken()).status())
                .isEqualTo(204);
        await(() -> totalXp(player) == 400);

        // The skills the deleted workout trained are back at nothing; the other workout still counts.
        JsonNode progression = api.get("/api/v1/progression", player.accessToken()).body();
        assertThat(progression.get("level").asInt()).isEqualTo(2);
        assertThat(skill(progression, "LEGS").get("xp").asLong()).isEqualTo(400);
        assertThat(skill(progression, "PUSH").get("xp").asLong()).isZero();
        assertThat(skill(progression, "PUSH").get("level").asInt()).isEqualTo(1);
        assertThat(skill(progression, "PULL").get("xp").asLong()).isZero();

        // Nothing was removed from the ledger: the awards are still there, each with its reversal.
        assertThat(jdbc.queryForList(
                        "select kind || ' ' || skill || ' ' || amount from xp_event where source_id = ?::uuid order by 1",
                        String.class,
                        deleted))
                .containsExactly("AWARD PULL 100", "AWARD PUSH 100", "REVERSAL PULL -100", "REVERSAL PUSH -100");

        // Only the workout that still exists is listed as paid.
        JsonNode paid = api.get(
                        "/api/v1/progression/workouts?workoutId=" + kept + "&workoutId=" + deleted, player.accessToken())
                .body();
        assertThat(paid).extracting(entry -> entry.get("workoutId").asString()).containsExactly(kept);

        // Deleting it again, or hearing about the deletion again, changes nothing.
        assertThat(api.delete("/api/v1/workouts/" + deleted, player.accessToken()).status())
                .isEqualTo(204);
        ledger.reverseWorkout(UUID.fromString(player.userId()), UUID.fromString(deleted));
        assertThat(totalXp(player)).isEqualTo(400);
        assertThat(count("xp_event where user_id = ?::uuid")).isEqualTo(1 + 4);
    }

    @Test
    void aWorkoutDeletedBeforeItWasPaidIsNeverPaid() {
        UUID userId = UUID.fromString(player.userId());
        UUID workoutId = Ids.newId();

        // The deletion overtakes the payout: both travel through the outbox, on threads of their own.
        ledger.reverseWorkout(userId, workoutId);
        ledger.payWorkout(new WorkoutFinished(
                workoutId, userId, END, List.of(new LoggedSet(Ids.newId(), ExerciseKind.WEIGHTS, Skill.PUSH, 8, null, null))));

        assertThat(totalXp(player)).isZero();
        assertThat(api.get("/api/v1/progression/workouts?workoutId=" + workoutId, player.accessToken()).body())
                .isEmpty();
    }

    @Test
    void aPayoutThatFailedIsTriedAgain() {
        // The ledger is out of reach for a moment, so the payout of this workout fails.
        jdbc.execute("alter table xp_event rename to xp_event_away");
        try {
            finishWorkout(reps("deadlift", 5), reps("deadlift", 5));
            await(() -> jdbc.queryForObject(
                            "select count(*) from event_publication where status = 'FAILED'", Integer.class)
                    == 1);
        } finally {
            jdbc.execute("alter table xp_event_away rename to xp_event");
        }
        assertThat(totalXp(player)).isZero();

        failedEventsJob.run();

        // 5 reps of 6 is 83 XP a set.
        await(() -> totalXp(player) == 166);
        await(() -> jdbc.queryForObject("select count(*) from event_publication", Integer.class) == 0);
    }

    @Test
    void askingAboutTooManyWorkoutsAtOnceIsRefused() {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 51; i++) {
            ids.add("workoutId=" + Ids.newId());
        }
        Reply reply = api.get("/api/v1/progression/workouts?" + String.join("&", ids), player.accessToken());

        assertThat(reply.status()).isEqualTo(400);
        assertThat(reply.code()).isEqualTo("too_many_workouts");
    }

    @Test
    void purgingAnAccountErasesItsProgression() {
        SignedIn bystander = api.register(newEmail());
        for (SignedIn user : List.of(player, bystander)) {
            api.put("/api/v1/workouts/" + Ids.newId(), workout(END, List.of(reps("bench-press", 8))), user.accessToken());
        }
        await(() -> totalXp(player) == 100 && totalXp(bystander) == 100);

        assertThat(api.delete("/api/v1/me", player.accessToken()).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", player.userId());
        purger.purgeDue();

        await(() -> count("xp_event where user_id = ?::uuid") == 0
                && count("player_progress where user_id = ?::uuid") == 0
                && count("skill_progress where user_id = ?::uuid") == 0);
        assertThat(totalXp(bystander)).isEqualTo(100);
    }

    /** The rules the simulator plays are the rules the game runs on. */
    @Test
    void theSimulatorsRulesAreTheRulesInForce() throws Exception {
        Rules played = Rules.fromJson(Files.readString(Path.of("src/test/resources/progression/rules.json")));

        assertThat(rulesInForce.get().rules())
                .as("src/test/resources/progression/rules.json and the newest row of progression_rules differ; "
                        + "new rules need a migration, and the file has to say the same")
                .isEqualTo(played);
    }

    /** Stores a finished workout with these sets for the player and returns its id. */
    @SafeVarargs
    private String finishWorkout(Map<String, Object>... sets) {
        String id = Ids.newId().toString();
        Reply reply = api.put("/api/v1/workouts/" + id, workout(END, List.of(sets)), player.accessToken());
        assertThat(reply.status()).isEqualTo(200);
        return id;
    }

    private static Map<String, Object> workout(Instant finishedAt, List<Map<String, Object>> sets) {
        Map<String, Object> body = new HashMap<>();
        body.put("startedAt", START.toString());
        if (finishedAt != null) {
            body.put("finishedAt", finishedAt.toString());
        }
        body.put("sets", sets);
        return body;
    }

    /** A set of reps. The weight is only there because some exercises need one; it earns nothing. */
    private Map<String, Object> reps(String slug, int reps) {
        return Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get(slug),
                "reps", reps,
                "weightKg", 40,
                "performedAt", START.toString());
    }

    private Map<String, Object> hold(String slug, int seconds) {
        return Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get(slug),
                "durationSeconds", seconds,
                "performedAt", START.toString());
    }

    private long totalXp(SignedIn user) {
        return api.get("/api/v1/progression", user.accessToken()).body().get("totalXp").asLong();
    }

    private static JsonNode skill(JsonNode progression, String name) {
        for (JsonNode skill : progression.get("skills")) {
            if (skill.get("skill").asString().equals(name)) {
                return skill;
            }
        }
        throw new AssertionError("no skill " + name);
    }

    /** Rows of the first signed-in player in {@code tableAndWhere}, which has one {@code ?} for their id. */
    private int count(String tableAndWhere) {
        return jdbc.queryForObject("select count(*) from " + tableAndWhere, Integer.class, player.userId());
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

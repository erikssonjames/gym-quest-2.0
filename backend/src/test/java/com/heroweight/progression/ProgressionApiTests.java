package com.heroweight.progression;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.integrity.AssessedSet;
import com.heroweight.integrity.Logging;
import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.platform.Ids;
import com.heroweight.platform.jobs.FailedEventsJob;
import com.heroweight.progression.ledger.Ledger;
import com.heroweight.progression.rules.Rules;
import com.heroweight.progression.rules.RulesInForce;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Skill;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
 * XP, levels and ranks: an assessed workout is paid, a deleted one is taken back, held XP waits for
 * its review, a day pays only so much, and none of it happens twice.
 */
@ApiIntegrationTest
class ProgressionApiTests {

    /** Noon yesterday (UTC): recent enough to count as logged on time, and never split over two days. */
    private static final Instant START =
            Instant.now().truncatedTo(ChronoUnit.DAYS).minus(12, ChronoUnit.HOURS);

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
    UUID playerId;
    Map<String, String> exercises;

    /** How many sets this test has made, so that each is done two minutes after the one before. */
    int setsMade;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
        playerId = UUID.fromString(player.userId());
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
        assertThat(progression.get("heldXp").asLong()).isZero();
        assertThat(progression.get("xpIntoLevel").asLong()).isZero();
        assertThat(progression.get("xpForLevel").asLong()).isEqualTo(368);
        assertThat(progression.get("rank").get("id").asString()).isEqualTo("novice");
        assertThat(progression.get("rank").get("name").asString()).isEqualTo("Novice");
        assertThat(progression.get("nextRank").get("id").asString()).isEqualTo("bronze");
        assertThat(progression.get("nextRank").get("level").asInt()).isEqualTo(10);
        assertThat(progression.get("ranks"))
                .extracting(rank -> rank.get("id").asString())
                .startsWith("novice", "bronze")
                .endsWith("legend");
        assertThat(progression.get("ranks").get(1).get("level").asInt()).isEqualTo(10);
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
                        "select sum(amount) from xp_event where source_id = ?::uuid and rules_version = 2", Long.class, id))
                .isEqualTo(500);

        // The phone repeats its write. The workout is not paid again.
        api.put(path, workout(END, sets), player.accessToken());
        JsonNode paid = api.get("/api/v1/progression/workouts?workoutId=" + id, player.accessToken()).body();
        assertThat(paid).hasSize(1);
        assertThat(paid.get(0).get("workoutId").asString()).isEqualTo(id);
        assertThat(paid.get(0).get("xp").asLong()).isEqualTo(500);
        assertThat(paid.get(0).has("heldXp")).isFalse();
        assertThat(paid.get(0).has("dailyLimitXp")).isFalse();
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
        WorkoutAssessed assessed = assessed(Ids.newId(), END, false, 1);

        ledger.payWorkout(assessed);
        ledger.payWorkout(assessed);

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
        assertThat(rowsOf(deleted))
                .containsExactly("AWARD PULL 100", "AWARD PUSH 100", "REVERSAL PULL -100", "REVERSAL PUSH -100");

        // Only the workout that still exists is listed as paid.
        JsonNode paid = api.get(
                        "/api/v1/progression/workouts?workoutId=" + kept + "&workoutId=" + deleted, player.accessToken())
                .body();
        assertThat(paid).extracting(entry -> entry.get("workoutId").asString()).containsExactly(kept);

        // Deleting it again, or hearing about the deletion again, changes nothing.
        assertThat(api.delete("/api/v1/workouts/" + deleted, player.accessToken()).status())
                .isEqualTo(204);
        ledger.reverseWorkout(playerId, UUID.fromString(deleted));
        assertThat(totalXp(player)).isEqualTo(400);
        assertThat(count("xp_event where user_id = ?::uuid")).isEqualTo(1 + 4);
    }

    @Test
    void aWorkoutDeletedBeforeItWasPaidIsNeverPaid() {
        UUID workoutId = Ids.newId();

        // The deletion overtakes the payout: both travel through the outbox, on threads of their own.
        ledger.reverseWorkout(playerId, workoutId);
        ledger.payWorkout(assessed(workoutId, END, false, 1));

        assertThat(totalXp(player)).isZero();
        assertThat(api.get("/api/v1/progression/workouts?workoutId=" + workoutId, player.accessToken()).body())
                .isEmpty();
    }

    @Test
    void heldXpIsNotPartOfTheLevelsUntilAReviewerLetsItThrough() {
        UUID workoutId = Ids.newId();
        String paidPath = "/api/v1/progression/workouts?workoutId=" + workoutId;

        ledger.payWorkout(assessed(workoutId, END, true, 4));
        ledger.payWorkout(assessed(workoutId, END, true, 4));

        // The XP is set aside. The player sees how much, and has none of it.
        assertThat(totalXp(player)).isZero();
        JsonNode held = api.get(paidPath, player.accessToken()).body().get(0);
        assertThat(held.get("xp").asLong()).isZero();
        assertThat(held.get("heldXp").asLong()).isEqualTo(400);
        assertThat(held.get("skills"))
                .extracting(entry -> entry.get("skill").asString() + " " + entry.get("xp").asLong())
                .containsExactly("LEGS 400");
        assertThat(rowsOf(workoutId.toString())).containsExactly("HOLD LEGS 400");
        // What is held over all workouts is said in one number, next to the levels it is not part of.
        UUID second = Ids.newId();
        ledger.payWorkout(assessed(second, END, true, 2));
        assertThat(heldXp(player)).isEqualTo(600);

        ledger.releaseWorkout(playerId, workoutId);
        ledger.releaseWorkout(playerId, workoutId);
        assertThat(heldXp(player)).isEqualTo(200);
        ledger.rejectWorkout(playerId, second);
        assertThat(heldXp(player)).isZero();

        assertThat(totalXp(player)).isEqualTo(400);
        JsonNode released = api.get(paidPath, player.accessToken()).body().get(0);
        assertThat(released.get("xp").asLong()).isEqualTo(400);
        assertThat(released.has("heldXp")).isFalse();
        assertThat(rowsOf(workoutId.toString())).containsExactly("HOLD LEGS 400", "RELEASE LEGS 400");

        // Turning it down now is too late, and deleting the workout takes back what the release paid.
        ledger.rejectWorkout(playerId, workoutId);
        assertThat(totalXp(player)).isEqualTo(400);
        ledger.reverseWorkout(playerId, workoutId);
        assertThat(totalXp(player)).isZero();
        assertThat(rowsOf(workoutId.toString()))
                .containsExactly("HOLD LEGS 400", "RELEASE LEGS 400", "REVERSAL LEGS -400");
    }

    @Test
    void xpAReviewerTookBackComesBackUnderASourceOfItsOwnWhenTheSanctionIsLifted() {
        UUID workoutId = Ids.newId();
        String paidPath = "/api/v1/progression/workouts?workoutId=" + workoutId;
        ledger.payWorkout(assessed(workoutId, END, false, 4));
        assertThat(totalXp(player)).isEqualTo(400);

        ledger.revokeWorkout(playerId, workoutId);
        ledger.revokeWorkout(playerId, workoutId);
        assertThat(totalXp(player)).isZero();
        assertThat(api.get(paidPath, player.accessToken()).body()).isEmpty();

        // The workout's own rows are closed for good. What is given back is rows of its own.
        ledger.reinstateWorkout(playerId, workoutId);
        ledger.reinstateWorkout(playerId, workoutId);
        assertThat(totalXp(player)).isEqualTo(400);
        JsonNode restored = api.get(paidPath, player.accessToken()).body().get(0);
        assertThat(restored.get("xp").asLong()).isEqualTo(400);
        assertThat(restored.get("skills"))
                .extracting(entry -> entry.get("skill").asString() + " " + entry.get("xp").asLong())
                .containsExactly("LEGS 400");
        assertThat(sourcedRowsOf(workoutId))
                .containsExactly("RESTORATION AWARD LEGS 400", "WORKOUT AWARD LEGS 400", "WORKOUT REVERSAL LEGS -400");

        // The player deletes it after all. Training's word reaches the workout's own rows, which are
        // closed already; integrity's reaches what was given back.
        ledger.reverseWorkout(playerId, workoutId);
        assertThat(totalXp(player)).isEqualTo(400);
        ledger.reverseRestoration(playerId, workoutId);
        ledger.reverseRestoration(playerId, workoutId);
        assertThat(totalXp(player)).isZero();
        assertThat(api.get(paidPath, player.accessToken()).body()).isEmpty();

        // A reinstatement that overtakes its revocation fails, so that it is handed in again.
        UUID early = Ids.newId();
        ledger.payWorkout(assessed(early, END, false, 1));
        assertThatThrownBy(() -> ledger.reinstateWorkout(playerId, early)).isInstanceOf(IllegalStateException.class);
        // One that arrives after the player deleted the workout gives nothing back.
        ledger.revokeWorkout(playerId, early);
        ledger.reverseRestoration(playerId, early);
        ledger.reinstateWorkout(playerId, early);
        assertThat(totalXp(player)).isZero();
    }

    @Test
    void heldXpThatIsTurnedDownIsNeverPaid() {
        UUID workoutId = Ids.newId();
        ledger.payWorkout(assessed(workoutId, END, true, 4));

        ledger.rejectWorkout(playerId, workoutId);
        ledger.rejectWorkout(playerId, workoutId);
        // Not by a release that comes after all, either.
        ledger.releaseWorkout(playerId, workoutId);

        assertThat(totalXp(player)).isZero();
        assertThat(api.get("/api/v1/progression/workouts?workoutId=" + workoutId, player.accessToken()).body())
                .isEmpty();
        assertThat(rowsOf(workoutId.toString())).containsExactly("HOLD LEGS 400", "REVERSAL null 0");

        // A held workout its player deletes is closed the same way: there is nothing to take back.
        UUID deleted = Ids.newId();
        ledger.payWorkout(assessed(deleted, END, true, 2));
        assertThat(heldXp(player)).isEqualTo(200);
        ledger.reverseWorkout(playerId, deleted);
        assertThat(heldXp(player)).isZero();
        ledger.releaseWorkout(playerId, deleted);
        assertThat(totalXp(player)).isZero();
    }

    @Test
    void aDecisionThatOvertakesItsHoldWaitsForIt() {
        UUID approved = Ids.newId();
        // A release with nothing to release fails, so that the outbox hands it in again later.
        assertThatThrownBy(() -> ledger.releaseWorkout(playerId, approved)).isInstanceOf(IllegalStateException.class);
        ledger.payWorkout(assessed(approved, END, true, 3));
        ledger.releaseWorkout(playerId, approved);
        assertThat(totalXp(player)).isEqualTo(300);

        // A refusal closes the workout, and the hold that arrives afterwards is not written.
        UUID refused = Ids.newId();
        ledger.rejectWorkout(playerId, refused);
        ledger.payWorkout(assessed(refused, END, true, 3));
        assertThat(rowsOf(refused.toString())).containsExactly("REVERSAL null 0");
        assertThat(totalXp(player)).isEqualTo(300);
    }

    @Test
    void theWorkoutsOfOneDayPayLessAndThenNothing() {
        UUID first = Ids.newId();
        UUID second = Ids.newId();
        UUID third = Ids.newId();
        UUID fourth = Ids.newId();

        // The first 3,000 XP of a day are paid in full.
        ledger.payWorkout(assessed(first, END, false, 30));
        assertThat(totalXp(player)).isEqualTo(3_000);

        // The next 3,000 at half. Held XP takes its place in the day like any other.
        ledger.payWorkout(assessed(second, END.plusSeconds(3600), true, 20));
        ledger.payWorkout(assessed(third, END.plusSeconds(7200), false, 20));
        assertThat(totalXp(player)).isEqualTo(3_000 + 500);
        // And nothing after that.
        ledger.payWorkout(assessed(fourth, END.plusSeconds(9000), false, 10));
        assertThat(totalXp(player)).isEqualTo(3_500);

        JsonNode paid = api.get(
                        "/api/v1/progression/workouts?workoutId=" + first + "&workoutId=" + second + "&workoutId=" + third
                                + "&workoutId=" + fourth,
                        player.accessToken())
                .body();
        assertThat(paid)
                .extracting(entry -> entry.get("xp").asLong() + " "
                        + (entry.has("heldXp") ? entry.get("heldXp").asLong() : "-") + " "
                        + (entry.has("dailyLimitXp") ? entry.get("dailyLimitXp").asLong() : "-"))
                .containsExactlyInAnyOrder("3000 - -", "0 1000 1000", "500 - 1500", "0 - 1000");

        // The next day starts from nothing again.
        ledger.payWorkout(assessed(Ids.newId(), END.plus(1, ChronoUnit.DAYS), false, 10));
        assertThat(totalXp(player)).isEqualTo(4_500);

        // A workout that is deleted frees its place in the day for workouts still to come. The ones
        // that were already paid stay as they are.
        ledger.reverseWorkout(playerId, first);
        assertThat(totalXp(player)).isEqualTo(1_500);
        ledger.payWorkout(assessed(Ids.newId(), END.plusSeconds(9900), false, 10));
        assertThat(totalXp(player)).isEqualTo(1_500 + 500);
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
                "performedAt", nextSetTime().toString());
    }

    private Map<String, Object> hold(String slug, int seconds) {
        return Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", exercises.get(slug),
                "durationSeconds", seconds,
                "performedAt", nextSetTime().toString());
    }

    /** Sets are done two minutes apart, as in a workout that is logged while it happens. */
    private Instant nextSetTime() {
        return START.plusSeconds(120L * setsMade++);
    }

    /**
     * What integrity would report about a workout of the player: this many full sets of leg
     * exercises, a different one each, so that every set is worth 100 XP.
     */
    private WorkoutAssessed assessed(UUID workoutId, Instant occurredAt, boolean held, int sets) {
        List<AssessedSet> done = new ArrayList<>();
        for (int i = 0; i < sets; i++) {
            done.add(new AssessedSet(Ids.newId(), ExerciseKind.WEIGHTS, Skill.LEGS, 8, null, null));
        }
        return new WorkoutAssessed(workoutId, playerId, occurredAt, Logging.LIVE, held, done);
    }

    /** The ledger rows of one workout, as {@code KIND SKILL amount}. */
    private List<String> rowsOf(String workoutId) {
        return jdbc.queryForList(
                "select kind || ' ' || coalesce(skill, 'null') || ' ' || amount from xp_event where source_id = ?::uuid order by 1",
                String.class,
                workoutId);
    }

    /** The ledger rows about one workout, as {@code SOURCE KIND SKILL amount}. */
    private List<String> sourcedRowsOf(UUID workoutId) {
        return jdbc.queryForList(
                "select source_type || ' ' || kind || ' ' || coalesce(skill, 'null') || ' ' || amount from xp_event "
                        + "where source_id = ? order by 1",
                String.class,
                workoutId);
    }

    private long totalXp(SignedIn user) {

        return api.get("/api/v1/progression", user.accessToken()).body().get("totalXp").asLong();
    }

    private long heldXp(SignedIn user) {
        return api.get("/api/v1/progression", user.accessToken()).body().get("heldXp").asLong();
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

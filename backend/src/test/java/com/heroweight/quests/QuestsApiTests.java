package com.heroweight.quests;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.integrity.AssessedSet;
import com.heroweight.integrity.Logging;
import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.platform.Ids;
import com.heroweight.quests.play.Settlement;
import com.heroweight.quests.rules.QuestRules;
import com.heroweight.quests.rules.QuestRulesInForce;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.ScriptedVideoInspector;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Skill;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Quests and badges from the outside: a finished workout moves today's quests, a reward is claimed
 * and paid, a deleted workout takes it back, badges pay by themselves, and a skill quest is proven
 * with a video a reviewer accepts. What other modules report about a workout that is not easily
 * staged over HTTP (held XP, a revocation) is handed to quests directly.
 */
@ApiIntegrationTest
class QuestsApiTests {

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
    Settlement settlement;

    @Autowired
    QuestRulesInForce rulesInForce;

    final HttpClient http = HttpClient.newHttpClient();

    TestApi api;
    SignedIn player;
    String zone;
    String benchPress;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
        // A time zone in which it is the middle of the day, so that no test runs across a midnight.
        int offset = 12 - Instant.now().atOffset(ZoneOffset.UTC).getHour();
        zone = ZoneOffset.ofHours(offset).getId();
        assertThat(api.patch("/api/v1/me", Map.of("timeZone", zone), player.accessToken()).status())
                .isEqualTo(200);
        for (JsonNode exercise : api.get("/api/v1/exercises", player.accessToken()).body()) {
            if (exercise.get("slug").asString().equals("bench-press")) {
                benchPress = exercise.get("id").asString();
            }
        }
    }

    @Test
    void aDayAndAWeekHaveOneQuestPerSlotAndStayAsTheyWereDrawn() {
        JsonNode board = board();

        assertThat(board.get("streakWeeks").asInt()).isZero();
        assertThat(board.get("today").get("period").asString()).isEqualTo(today().toString());
        assertThat(board.get("today").get("quests")).hasSize(3);
        assertThat(board.get("week").get("quests")).hasSize(3);
        assertThat(LocalDate.parse(board.get("week").get("period").asString()).getDayOfWeek().getValue())
                .isEqualTo(1);
        assertThat(Instant.parse(board.get("today").get("endsAt").asString()))
                .isBetween(Instant.now(), Instant.now().plus(Duration.ofHours(24)));
        // The easy one first, the long one last.
        assertThat(board.get("today").get("quests"))
                .extracting(quest -> quest.get("xp").asInt())
                .containsExactly(40, 80, 120);
        assertThat(board.get("week").get("quests"))
                .extracting(quest -> quest.get("xp").asInt())
                .containsExactly(150, 250, 400);
        for (JsonNode quest : board.get("today").get("quests")) {
            assertThat(quest.get("kind").asString()).isEqualTo("DAILY");
            assertThat(quest.get("state").asString()).isEqualTo("OPEN");
            assertThat(quest.get("progress").asLong()).isZero();
            assertThat(quest.get("period").asString()).isEqualTo(today().toString());
        }
        assertThat(board.get("earlier")).isEmpty();
        // The journey starts with its first step, and the skill quests with the ones nothing comes before.
        assertThat(board.get("journey").get("done").asInt()).isZero();
        assertThat(board.get("journey").get("total").asInt()).isEqualTo(8);
        assertThat(board.get("journey").get("quests"))
                .extracting(quest -> quest.get("id").asString())
                .containsExactly("journey-first-workout");
        assertThat(board.get("skill"))
                .extracting(quest -> quest.get("id").asString())
                .containsExactly("skill-pull-up-1", "skill-push-up-20", "skill-pistol-squat", "skill-plank-120");

        // Asking again draws nothing new, for this player or another.
        SignedIn other = api.register(newEmail());
        api.patch("/api/v1/me", Map.of("timeZone", zone), other.accessToken());
        assertThat(ids(board().get("today"))).isEqualTo(ids(board.get("today")));
        assertThat(ids(api.get("/api/v1/quests", other.accessToken()).body().get("today")))
                .isEqualTo(ids(board.get("today")));
        assertThat(count("quest_rotation where kind = 'DAILY' and period_start = ?::date", today().toString()))
                .isEqualTo(3);
    }

    @Test
    void aFinishedWorkoutMovesQuestsAndAClaimedRewardIsPaidOnce() {
        // Five sets of eight reps: enough for whichever easy quest today has.
        String workout = finishWorkout(5);
        await(() -> totalXp() == 500);

        JsonNode board = board();
        JsonNode easy = board.get("today").get("quests").get(0);
        assertThat(easy.get("state").asString()).isEqualTo("CLAIMABLE");
        assertThat(easy.get("progress").asLong()).isEqualTo(easy.get("target").asLong());
        assertThat(board.get("streakWeeks").asInt()).isEqualTo(1);
        JsonNode firstStep = board.get("journey").get("quests").get(0);
        assertThat(firstStep.get("state").asString()).isEqualTo("CLAIMABLE");

        // Claiming pays the quest's XP, outside the day's limit, and once however often it is sent.
        String claim = "/api/v1/quests/" + easy.get("id").asString() + "/claim?period=" + today();
        Reply claimed = api.put(claim, null, player.accessToken());
        assertThat(claimed.status()).isEqualTo(200);
        assertThat(claimed.text("state")).isEqualTo("CLAIMED");
        assertThat(api.put(claim, null, player.accessToken()).text("state")).isEqualTo("CLAIMED");
        await(() -> totalXp() == 540);
        assertThat(board().get("today").get("quests").get(0).get("state").asString()).isEqualTo("CLAIMED");

        // The journey moves on one step when the step before was claimed.
        assertThat(api.put("/api/v1/quests/journey-days-3/claim", null, player.accessToken()).code())
                .isEqualTo("quest_locked");
        assertThat(api.put("/api/v1/quests/journey-first-workout/claim", null, player.accessToken()).text("state"))
                .isEqualTo("CLAIMED");
        await(() -> totalXp() == 640);
        JsonNode journey = board().get("journey");
        assertThat(journey.get("done").asInt()).isEqualTo(1);
        assertThat(journey.get("quests").get(0).get("id").asString()).isEqualTo("journey-days-3");
        assertThat(journey.get("quests").get(0).get("progress").asLong()).isEqualTo(1);
        assertThat(api.put("/api/v1/quests/journey-days-3/claim", null, player.accessToken()).code())
                .isEqualTo("quest_not_done");

        // What cannot be claimed.
        String hard = board.get("today").get("quests").get(2).get("id").asString();
        assertThat(api.put("/api/v1/quests/" + hard + "/claim?period=" + today(), null, player.accessToken())
                        .code())
                .isEqualTo("quest_not_done");
        assertThat(api.put("/api/v1/quests/no-such-quest/claim", null, player.accessToken()).code())
                .isEqualTo("quest_not_found");
        // A daily quest is claimed for its day, and only for a day it was drawn for.
        assertThat(api.put("/api/v1/quests/" + easy.get("id").asString() + "/claim", null, player.accessToken())
                        .code())
                .isEqualTo("quest_not_found");
        assertThat(api.put(
                                "/api/v1/quests/" + easy.get("id").asString() + "/claim?period=" + today().plusDays(1),
                                null,
                                player.accessToken())
                        .code())
                .isEqualTo("quest_not_found");
        // Nobody claims with somebody else's workout.
        SignedIn other = api.register(newEmail());
        api.patch("/api/v1/me", Map.of("timeZone", zone), other.accessToken());
        assertThat(api.put(claim, null, other.accessToken()).code()).isEqualTo("quest_not_done");

        // Deleting the workout takes back what it earned in quests, with its own XP.
        assertThat(api.delete("/api/v1/workouts/" + workout, player.accessToken()).status()).isEqualTo(204);
        await(() -> totalXp() == 0);
        JsonNode after = board();
        assertThat(after.get("today").get("quests").get(0).get("state").asString()).isEqualTo("OPEN");
        assertThat(after.get("today").get("quests").get(0).get("progress").asLong()).isZero();
        assertThat(after.get("journey").get("done").asInt()).isZero();
        assertThat(after.get("streakWeeks").asInt()).isZero();

        // Done again, it is claimed again, as a new payout.
        finishWorkout(5);
        await(() -> totalXp() == 500);
        assertThat(api.put(claim, null, player.accessToken()).text("state")).isEqualTo("CLAIMED");
        await(() -> totalXp() == 540);
        assertThat(count("quest_claim where user_id = ?::uuid", player.userId())).isEqualTo(3);
        assertThat(count("quest_claim where withdrawn_at is null and user_id = ?::uuid", player.userId()))
                .isEqualTo(1);
    }

    @Test
    void aQuestOfADayThatIsOverCanStillBeClaimedForAWhile() {
        finishWorkout(5);
        await(() -> totalXp() == 500);
        String easy = board().get("today").get("quests").get(0).get("id").asString();
        assertThat(rulesInForce.get().claim().days()).isEqualTo(7);

        // The same workout, three days ago: its day is over, its quest is still ready.
        jdbc.update("update quest_activity set day = day - 3 where user_id = ?::uuid", player.userId());
        jdbc.update(
                "insert into quest_rotation (kind, period_start, slot, quest_id) values ('DAILY', ?::date, 1, ?) "
                        + "on conflict do nothing",
                today().minusDays(3).toString(),
                easy);
        JsonNode board = board();
        assertThat(board.get("today").get("quests").get(0).get("progress").asLong()).isZero();
        JsonNode ready = null;
        for (JsonNode quest : board.get("earlier")) {
            if (quest.get("kind").asString().equals("DAILY") && quest.get("xp").asInt() == 40) {
                ready = quest;
            }
        }
        assertThat(ready).isNotNull();
        assertThat(ready.get("period").asString()).isEqualTo(today().minusDays(3).toString());
        String path = "/api/v1/quests/" + ready.get("id").asString() + "/claim?period=";
        assertThat(api.put(path + today().minusDays(3), null, player.accessToken()).text("state"))
                .isEqualTo("CLAIMED");
        await(() -> totalXp() == 540);

        // Eight days ago is too long ago.
        jdbc.update("update quest_activity set day = day - 5 where user_id = ?::uuid", player.userId());
        jdbc.update(
                "insert into quest_rotation (kind, period_start, slot, quest_id) values ('DAILY', ?::date, 1, ?) "
                        + "on conflict do nothing",
                today().minusDays(8).toString(),
                easy);
        assertThat(board().get("earlier"))
                .noneMatch(quest -> quest.get("kind").asString().equals("DAILY"));
        assertThat(api.put("/api/v1/quests/" + easy + "/claim?period=" + today().minusDays(8), null, player.accessToken())
                        .code())
                .isEqualTo("claim_expired");
    }

    @Test
    void aBadgeTierPaysByItselfAndGoesWhenTheCountFallsBelowIt() {
        JsonNode locked = badge("frequent-lifter");
        assertThat(locked.get("tier").asInt()).isZero();
        assertThat(locked.get("tiers").asInt()).isEqualTo(7);
        assertThat(locked.get("target").asLong()).isEqualTo(5);
        assertThat(locked.get("xp").asLong()).isEqualTo(100);
        assertThat(locked.has("tierXp")).isFalse();
        assertThat(locked.get("metric").asString()).isEqualTo("WORKOUTS");

        // Five workouts, as integrity would report them.
        List<UUID> workouts = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            workouts.add(assessed(false, Logging.LIVE, 2));
        }

        // Tier 1 of the badge pays 100 XP, and nobody had to claim it.
        await(() -> totalXp() == 100);
        JsonNode reached = badge("frequent-lifter");
        assertThat(reached.get("tier").asInt()).isEqualTo(1);
        assertThat(reached.get("progress").asLong()).isEqualTo(5);
        assertThat(reached.get("target").asLong()).isEqualTo(25);
        // The badge says what the tier it holds paid, and what the next one will.
        assertThat(reached.get("tierXp").asLong()).isEqualTo(100);
        assertThat(reached.get("xp").asLong()).isEqualTo(250);
        assertThat(badge("set-collector").get("progress").asLong()).isEqualTo(10);
        assertThat(badge("push-specialist").get("progress").asLong()).isEqualTo(10);
        assertThat(badge("pull-specialist").get("progress").asLong()).isZero();
        assertThat(badge("consistent-lifter").get("progress").asLong()).isEqualTo(1);

        // Hearing of a workout twice awards nothing twice.
        settlement.assessed(event(workouts.get(0), false, Logging.LIVE, 2));
        assertThat(count("badge_award where user_id = ?::uuid", player.userId())).isEqualTo(1);

        // A reviewer takes one workout's XP back: four are left, and the tier goes.
        settlement.revoked(UUID.fromString(player.userId()), workouts.get(4));
        await(() -> totalXp() == 0);
        assertThat(badge("frequent-lifter").get("tier").asInt()).isZero();
        assertThat(badge("frequent-lifter").get("progress").asLong()).isEqualTo(4);

        // The sanction is lifted: the tier is reached again, as a new award.
        settlement.reinstated(UUID.fromString(player.userId()), workouts.get(4));
        await(() -> totalXp() == 100);
        assertThat(badge("frequent-lifter").get("tier").asInt()).isEqualTo(1);
        assertThat(count("badge_award where user_id = ?::uuid", player.userId())).isEqualTo(2);
        // It cannot be revoked a second time, and a lifting heard twice changes nothing.
        settlement.revoked(UUID.fromString(player.userId()), workouts.get(4));
        settlement.reinstated(UUID.fromString(player.userId()), workouts.get(4));
        assertThat(badge("frequent-lifter").get("progress").asLong()).isEqualTo(5);
    }

    @Test
    void aWorkoutCountsOnIntegritysWord() {
        UUID userId = UUID.fromString(player.userId());

        // Held XP: the workout counts once a reviewer has let it through, and never if they did not.
        UUID held = assessed(true, Logging.LIVE, 5);
        assertThat(setsCounted()).isZero();
        settlement.reviewed(userId, held, true);
        assertThat(setsCounted()).isEqualTo(5);
        UUID turnedDown = assessed(true, Logging.LIVE, 5);
        settlement.reviewed(userId, turnedDown, false);
        assertThat(setsCounted()).isEqualTo(5);

        // Typed in afterwards counts; received too late does not.
        assessed(false, Logging.AFTERWARDS, 3);
        assertThat(setsCounted()).isEqualTo(8);
        assessed(false, Logging.TOO_LATE, 4);
        assertThat(setsCounted()).isEqualTo(8);

        // A deletion that overtakes its workout keeps the workout from ever counting.
        UUID gone = Ids.newId();
        settlement.deleted(userId, gone);
        settlement.assessed(event(gone, false, Logging.LIVE, 6));
        assertThat(setsCounted()).isEqualTo(8);

        // A lifting that overtakes its sanction leaves the workout standing.
        UUID standing = assessed(false, Logging.LIVE, 2);
        settlement.reinstated(userId, standing);
        settlement.revoked(userId, standing);
        assertThat(setsCounted()).isEqualTo(10);
    }

    @Test
    void aSkillQuestIsProvenWithAVideoAReviewerAccepts() {
        SignedIn reviewer = reviewer();
        String quest = "/api/v1/quests/skill-pull-up-1";
        String first = Ids.newId().toString();
        String firstVideo = uploadAndAwaitReady();

        // What cannot be handed in: nothing, somebody else's video, a video for a quest that is not one.
        assertThat(api.put(quest + "/submissions/" + first, Map.of(), player.accessToken()).status())
                .isEqualTo(400);
        SignedIn other = api.register(newEmail());
        assertThat(api.put(quest + "/submissions/" + Ids.newId(), Map.of("videoId", firstVideo), other.accessToken())
                        .code())
                .isEqualTo("video_not_ready");
        assertThat(api.put(
                                "/api/v1/quests/journey-first-workout/submissions/" + Ids.newId(),
                                Map.of("videoId", firstVideo),
                                player.accessToken())
                        .code())
                .isEqualTo("quest_not_found");
        // The next quest of the line is not open yet.
        assertThat(api.put(
                                "/api/v1/quests/skill-pull-up-10/submissions/" + Ids.newId(),
                                Map.of("videoId", firstVideo),
                                player.accessToken())
                        .code())
                .isEqualTo("quest_locked");
        // And a quest that is proven with a video cannot be claimed without one.
        assertThat(api.put(quest + "/claim", null, player.accessToken()).code()).isEqualTo("quest_not_done");

        Reply sent = api.put(quest + "/submissions/" + first, Map.of("videoId", firstVideo), player.accessToken());
        assertThat(sent.status()).isEqualTo(200);
        assertThat(sent.text("state")).isEqualTo("OPEN");
        assertThat(sent.body().get("submission").get("status").asString()).isEqualTo("PENDING");
        assertThat(sent.body().get("submission").get("videoId").asString()).isEqualTo(firstVideo);
        // The phone names the submission, so sending it again hands in nothing new.
        assertThat(api.put(quest + "/submissions/" + first, Map.of("videoId", firstVideo), player.accessToken())
                        .status())
                .isEqualTo(200);
        String secondVideo = uploadAndAwaitReady();
        assertThat(api.put(quest + "/submissions/" + first, Map.of("videoId", secondVideo), player.accessToken())
                        .code())
                .isEqualTo("submission_mismatch");
        assertThat(api.put(quest + "/submissions/" + Ids.newId(), Map.of("videoId", secondVideo), player.accessToken())
                        .code())
                .isEqualTo("already_submitted");

        // It waits in the review queue with its video and the standard it has to meet.
        await(() -> review(reviewer, first) != null);
        JsonNode review = review(reviewer, first);
        assertThat(review.get("kind").asString()).isEqualTo("QUEST_VIDEO");
        assertThat(review.get("videoId").asString()).isEqualTo(firstVideo);
        assertThat(review.get("summary").asString()).isEqualTo("A video for the skill quest \"One strict pull-up\".");
        assertThat(review.get("notes").get(0).asString()).startsWith("It has to show: One pull-up from a dead hang");
        assertThat(review.get("notes").get(1).asString()).isEqualTo("Accepting it lets the player claim 500 XP.");
        await(() -> api.get("/api/v1/media/videos/" + firstVideo, player.accessToken())
                .body()
                .get("underReview")
                .asBoolean());

        // Turned down: the player reads why, and can hand in another.
        decide(reviewer, review, false, "The chin stays below the bar.");
        await(() -> skillQuest("skill-pull-up-1").get("submission").get("status").asString().equals("REJECTED"));
        JsonNode rejected = skillQuest("skill-pull-up-1");
        assertThat(rejected.get("state").asString()).isEqualTo("OPEN");
        assertThat(rejected.get("submission").get("note").asString()).isEqualTo("The chin stays below the bar.");
        // A video proves one thing, once.
        assertThat(api.put(quest + "/submissions/" + Ids.newId(), Map.of("videoId", firstVideo), player.accessToken())
                        .code())
                .isEqualTo("video_not_ready");

        String second = Ids.newId().toString();
        assertThat(api.put(quest + "/submissions/" + second, Map.of("videoId", secondVideo), player.accessToken())
                        .status())
                .isEqualTo(200);
        await(() -> review(reviewer, second) != null);
        assertThat(review(reviewer, second).get("notes"))
                .extracting(JsonNode::asString)
                .contains("An earlier video of the player for this quest was turned down.");

        // Accepted: the quest is done, and claiming it pays into the skill it names.
        decide(reviewer, review(reviewer, second), true, null);
        await(() -> skillQuest("skill-pull-up-1").get("state").asString().equals("CLAIMABLE"));
        assertThat(skillQuest("skill-pull-up-1").get("progress").asLong()).isEqualTo(1);
        assertThat(api.put(quest + "/claim", null, player.accessToken()).text("state")).isEqualTo("CLAIMED");
        await(() -> totalXp() == 500);
        JsonNode progression = api.get("/api/v1/progression", player.accessToken()).body();
        for (JsonNode skill : progression.get("skills")) {
            assertThat(skill.get("xp").asLong()).isEqualTo(skill.get("skill").asString().equals("PULL") ? 500 : 0);
        }
        assertThat(api.put(quest + "/submissions/" + Ids.newId(), Map.of("videoId", uploadAndAwaitReady()), player.accessToken())
                        .code())
                .isEqualTo("quest_done");

        // The next quest of its line shows up, and the done one stays on the list.
        assertThat(board().get("skill"))
                .extracting(found -> found.get("id").asString())
                .startsWith("skill-pull-up-1", "skill-pull-up-10")
                .doesNotContain("skill-muscle-up");
        assertThat(skillQuest("skill-pull-up-1").get("state").asString()).isEqualTo("CLAIMED");
    }

    @Test
    void theDayIsThePlayersOwn() {
        assertThat(api.get("/api/v1/me", player.accessToken()).text("timeZone")).isEqualTo(zone);
        Reply unknown = api.patch("/api/v1/me", Map.of("timeZone", "Mars/Olympus_Mons"), player.accessToken());
        assertThat(unknown.status()).isEqualTo(400);
        assertThat(unknown.code()).isEqualTo("unknown_time_zone");

        // Fourteen hours ahead of UTC and twelve behind are never on the same day.
        assertThat(api.patch("/api/v1/me", Map.of("timeZone", "Pacific/Kiritimati"), player.accessToken()).status())
                .isEqualTo(200);
        LocalDate east = LocalDate.parse(board().get("today").get("period").asString());
        assertThat(east).isEqualTo(LocalDate.now(ZoneId.of("Pacific/Kiritimati")));
        assertThat(api.patch("/api/v1/me", Map.of("timeZone", "Etc/GMT+12"), player.accessToken()).status())
                .isEqualTo(200);
        LocalDate west = LocalDate.parse(board().get("today").get("period").asString());
        assertThat(west).isEqualTo(LocalDate.now(ZoneId.of("Etc/GMT+12")));
        assertThat(east).isAfter(west);

        // An account whose phone has not said yet counts in UTC.
        SignedIn fresh = api.register(newEmail());
        assertThat(api.get("/api/v1/me", fresh.accessToken()).body().has("timeZone")).isFalse();
        assertThat(api.get("/api/v1/quests", fresh.accessToken()).body().get("today").get("period").asString())
                .isEqualTo(LocalDate.now(ZoneOffset.UTC).toString());
    }

    @Test
    void purgingAnAccountErasesItsQuests() {
        finishWorkout(5);
        await(() -> totalXp() == 500);
        assertThat(api.put("/api/v1/quests/journey-first-workout/claim", null, player.accessToken()).status())
                .isEqualTo(200);
        String video = uploadAndAwaitReady();
        assertThat(api.put(
                                "/api/v1/quests/skill-plank-120/submissions/" + Ids.newId(),
                                Map.of("videoId", video),
                                player.accessToken())
                        .status())
                .isEqualTo(200);
        for (int i = 0; i < 4; i++) {
            assessed(false, Logging.LIVE, 1);
        }
        await(() -> count("badge_award where user_id = ?::uuid", player.userId()) == 1);

        assertThat(api.delete("/api/v1/me", player.accessToken()).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", player.userId());
        purger.purgeDue();

        await(() -> count("quest_activity where user_id = ?::uuid", player.userId()) == 0
                && count("quest_claim where user_id = ?::uuid", player.userId()) == 0
                && count("quest_submission where user_id = ?::uuid", player.userId()) == 0
                && count("badge_award where user_id = ?::uuid", player.userId()) == 0);
    }

    /** The rules a migration stored are the rules the file next to the tests says. */
    @Test
    void theRulesFileIsTheRulesInForce() throws Exception {
        QuestRules written = QuestRules.fromJson(Files.readString(Path.of("src/test/resources/quests/rules.json")));

        assertThat(rulesInForce.get())
                .as("src/test/resources/quests/rules.json and the newest row of quest_rules differ; "
                        + "new rules need a migration, and the file has to say the same")
                .isEqualTo(written);
    }

    /** Stores a finished workout of this many bench press sets, logged live a few minutes ago. */
    private String finishWorkout(int sets) {
        Instant finishedAt = Instant.now().minus(Duration.ofMinutes(1));
        Instant startedAt = finishedAt.minus(Duration.ofMinutes(sets * 2L + 2));
        List<Map<String, Object>> logged = new ArrayList<>();
        for (int i = 1; i <= sets; i++) {
            logged.add(Map.of(
                    "id", Ids.newId().toString(),
                    "exerciseId", benchPress,
                    "reps", 8,
                    "weightKg", 60,
                    "performedAt", startedAt.plusSeconds(i * 120L).toString()));
        }
        String id = Ids.newId().toString();
        Reply reply = api.put(
                "/api/v1/workouts/" + id,
                Map.of("startedAt", startedAt.toString(), "finishedAt", finishedAt.toString(), "sets", logged),
                player.accessToken());
        assertThat(reply.status()).isEqualTo(200);
        return id;
    }

    /** Hands quests a workout of the player's as integrity would report it, and returns its id. */
    private UUID assessed(boolean held, Logging logging, int sets) {
        UUID workoutId = Ids.newId();
        settlement.assessed(event(workoutId, held, logging, sets));
        return workoutId;
    }

    private WorkoutAssessed event(UUID workoutId, boolean held, Logging logging, int sets) {
        List<AssessedSet> done = new ArrayList<>();
        for (int i = 0; i < sets; i++) {
            done.add(new AssessedSet(UUID.fromString(benchPress), ExerciseKind.WEIGHTS, Skill.PUSH, 8, null, null));
        }
        return new WorkoutAssessed(workoutId, UUID.fromString(player.userId()), Instant.now(), logging, held, done);
    }

    private JsonNode board() {
        Reply board = api.get("/api/v1/quests", player.accessToken());
        assertThat(board.status()).isEqualTo(200);
        return board.body();
    }

    private JsonNode skillQuest(String id) {
        for (JsonNode quest : board().get("skill")) {
            if (quest.get("id").asString().equals(id)) {
                return quest;
            }
        }
        throw new AssertionError("no skill quest " + id + " on the board");
    }

    private JsonNode badge(String id) {
        for (JsonNode badge : api.get("/api/v1/badges", player.accessToken()).body()) {
            if (badge.get("id").asString().equals(id)) {
                return badge;
            }
        }
        throw new AssertionError("no badge " + id);
    }

    /** How many sets count for the player, as the badge that counts all of them sees it. */
    private long setsCounted() {
        return badge("set-collector").get("progress").asLong();
    }

    private static List<String> ids(JsonNode period) {
        List<String> ids = new ArrayList<>();
        period.get("quests").forEach(quest -> ids.add(quest.get("id").asString()));
        return ids;
    }

    /** Today, in the time zone the test gave the player. */
    private LocalDate today() {
        return LocalDate.now(ZoneOffset.of(zone));
    }

    private long totalXp() {
        return api.get("/api/v1/progression", player.accessToken()).body().get("totalXp").asLong();
    }

    /** Uploads a test video of one part as the player and waits for its check. Returns its id. */
    private String uploadAndAwaitReady() {
        byte[] file = new byte[400];
        Arrays.fill(file, (byte) '.');
        byte[] header = ScriptedVideoInspector.header(20).getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(header, 0, file, 0, header.length);

        String id = Ids.newId().toString();
        Reply started = api.put(
                "/api/v1/media/videos/" + id,
                Map.of("source", "CAMERA", "contentType", "video/mp4", "sizeBytes", file.length),
                player.accessToken());
        assertThat(started.status()).isEqualTo(200);
        assertThat(put(started.body().get("parts").get(0).get("url").asString(), file)).isEqualTo(200);
        assertThat(api.post("/api/v1/media/videos/" + id + "/completion", null, player.accessToken()).status())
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

package com.heroweight.coach;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.coach.ai.Brief;
import com.heroweight.coach.ai.Goal;
import com.heroweight.identity.AccountPurged;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.ScriptedCoach;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import com.heroweight.training.Equipment;
import com.heroweight.training.Exercises;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/** Having a workout built with AI: who may, how often, what is sent, and what comes back. */
@ApiIntegrationTest
class CoachApiTests {

    private static final String COACH = "/api/v1/coach";
    private static final String CONSENT = COACH + "/consent";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    ScriptedCoach ai;

    @Autowired
    Exercises exercises;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    TransactionTemplate transaction;

    TestApi api;
    SignedIn player;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
    }

    @Test
    void nothingIsSentBeforeThePlayerAgrees() {
        JsonNode state = state(player);
        assertThat(state.get("available").asBoolean()).isTrue();
        assertThat(state.get("consented").asBoolean()).isFalse();
        assertThat(state.get("tries").asInt()).isEqualTo(3);
        assertThat(state.get("triesLeft").asInt()).isEqualTo(3);
        assertThat(state.has("latest")).isFalse();

        String wish = unique("before agreeing");
        Reply refused = ask(player, Ids.newId(), Map.of("wish", wish));
        assertThat(refused.status()).isEqualTo(403);
        assertThat(refused.body().get("code").asString()).isEqualTo("ai_consent_required");
        assertThat(ai.briefWith(wish)).isNull();

        assertThat(api.get(COACH, null).status()).isEqualTo(401);
    }

    @Test
    void aWorkoutIsBuiltAndCanBeSavedAsAPlan() {
        agree(player);
        UUID id = Ids.newId();
        Reply started = ask(player, id, Map.of());
        assertThat(started.status()).isEqualTo(200);
        assertThat(started.body().get("id").asString()).isEqualTo(id.toString());

        JsonNode draft = finished(player, id);
        assertThat(draft.get("status").asString()).isEqualTo("READY");
        assertThat(draft.get("asked").get("goal").asString()).isEqualTo("GENERAL");
        assertThat(draft.get("asked").get("minutes").asInt()).isEqualTo(45);
        JsonNode workout = draft.get("workout");
        assertThat(workout.get("name").asString()).isEqualTo("Push day");
        assertThat(workout.get("why").asString()).isEqualTo("It fits the time you have.");
        JsonNode bench = workout.get("exercises").get(0);
        assertThat(bench.get("exerciseId").asString()).isEqualTo(idOf("bench-press"));
        assertThat(bench.get("targetSets").asInt()).isEqualTo(4);
        assertThat(bench.get("targetReps").asInt()).isEqualTo(8);
        assertThat(bench.has("targetSeconds")).isFalse();
        JsonNode plank = workout.get("exercises").get(1);
        assertThat(plank.get("targetSeconds").asInt()).isEqualTo(45);
        assertThat(plank.has("targetReps")).isFalse();

        // It is a proposal: nothing was saved, and what comes back can be saved as it is.
        assertThat(api.get("/api/v1/workout-plans", player.accessToken()).body()).isEmpty();
        assertThat(api.put(
                                "/api/v1/workout-plans/" + Ids.newId(),
                                Map.of("name", workout.get("name").asString(), "exercises", workout.get("exercises")),
                                player.accessToken())
                        .status())
                .isEqualTo(200);

        JsonNode state = state(player);
        assertThat(state.get("triesLeft").asInt()).isEqualTo(2);
        assertThat(state.get("latest").get("id").asString()).isEqualTo(id.toString());

        // Nobody else can read it.
        SignedIn other = api.register(newEmail());
        assertThat(api.get(draftPath(id), other.accessToken()).status()).isEqualTo(404);
        agree(other);
        assertThat(ask(other, id, Map.of()).body().get("code").asString()).isEqualTo("id_in_use");
    }

    @Test
    void theAiIsToldWhatItNeedsAndNothingAboutWhoAsks() {
        agree(player);
        Instant now = Instant.now();
        finishBenchPress(now.minus(Duration.ofHours(1)));

        String wish = unique("no jumping");
        UUID id = Ids.newId();
        ask(
                player,
                id,
                Map.of("goal", "STRENGTH", "minutes", 35, "equipment", List.of("DUMBBELL"), "wish", "  " + wish + " "));
        finished(player, id);

        Brief brief = ai.briefWith(wish);
        assertThat(brief.goal()).isEqualTo(Goal.STRENGTH);
        assertThat(brief.minutes()).isEqualTo(35);
        assertThat(brief.change()).isNull();
        assertThat(brief.recent()).containsExactly(new Brief.Trained("bench-press", 2));
        assertThat(brief.choices())
                .extracting(Exercises.Choice::equipment)
                .containsOnly(Equipment.DUMBBELL, Equipment.NONE);
        // The whole brief in words: no weight that was lifted, no id, no name.
        assertThat(brief.toString()).doesNotContain(player.userId()).doesNotContain("57.5");
    }

    @Test
    void anotherVersionIsBuiltFromTheOneBefore() {
        agree(player);
        UUID first = Ids.newId();
        ask(player, first, Map.of());
        finished(player, first);

        String wish = unique("shorter");
        UUID second = Ids.newId();
        assertThat(ask(player, second, Map.of("wish", wish, "changes", first.toString())).status())
                .isEqualTo(200);
        finished(player, second);

        Brief brief = ai.briefWith(wish);
        assertThat(brief.change().name()).isEqualTo("Push day");
        assertThat(brief.change().lines()).extracting("slug").containsExactly("bench-press", "plank");
        assertThat(brief.change().lines()).extracting("amount").containsExactly(8, 45);

        // Not somebody else's, and not one that is gone.
        SignedIn other = api.register(newEmail());
        agree(other);
        Reply refused = ask(other, Ids.newId(), Map.of("changes", first.toString()));
        assertThat(refused.status()).isEqualTo(404);
        assertThat(refused.body().get("code").asString()).isEqualTo("draft_not_found");
        assertThat(state(other).get("triesLeft").asInt()).isEqualTo(3);
    }

    @Test
    void whatTheAiGetsWrongIsPutRight() {
        agree(player);
        UUID id = Ids.newId();
        ask(player, id, Map.of("wish", "nonsense"));

        JsonNode workout = finished(player, id).get("workout");
        assertThat(workout.get("name").asString()).isEqualTo("Workout from AI");
        assertThat(workout.get("exercises")).hasSize(2);
        JsonNode bench = workout.get("exercises").get(0);
        assertThat(bench.get("targetSets").asInt()).isEqualTo(20);
        assertThat(bench.get("targetReps").asInt()).isEqualTo(1);
        JsonNode plank = workout.get("exercises").get(1);
        assertThat(plank.get("targetSets").asInt()).isEqualTo(1);
        assertThat(plank.get("targetSeconds").asInt()).isEqualTo(600);
    }

    @Test
    void aDraftThatFailedCostsNoTry() {
        agree(player);
        for (Map.Entry<String, String> failure : Map.of(
                        "no-answer", "NO_ANSWER", "declined", "DECLINED", "broken", "NO_ANSWER")
                .entrySet()) {
            UUID id = Ids.newId();
            ask(player, id, Map.of("wish", failure.getKey()));
            JsonNode draft = finished(player, id);
            assertThat(draft.get("status").asString()).isEqualTo("FAILED");
            assertThat(draft.get("problem").asString()).as(failure.getKey()).isEqualTo(failure.getValue());
            assertThat(draft.has("workout")).isFalse();
        }
        JsonNode state = state(player);
        assertThat(state.get("triesLeft").asInt()).isEqualTo(3);
        assertThat(state.has("latest")).isFalse();

        // But nobody can go on failing all day: six a day in the test profile.
        for (int i = 0; i < 3; i++) {
            UUID id = Ids.newId();
            assertThat(ask(player, id, Map.of("wish", "declined")).status()).isEqualTo(200);
        }
        Reply enough = ask(player, Ids.newId(), Map.of());
        assertThat(enough.status()).isEqualTo(429);
        assertThat(enough.body().get("code").asString()).isEqualTo("slow_down");
    }

    @Test
    void threeAreFreeAndThenItTakesPlusOrPlusMax() {
        agree(player);
        for (int i = 0; i < 3; i++) {
            UUID id = Ids.newId();
            ask(player, id, Map.of());
            finished(player, id);
        }
        Reply refused = ask(player, Ids.newId(), Map.of());
        assertThat(refused.status()).isEqualTo(402);
        assertThat(refused.body().get("code").asString()).isEqualTo("membership_required");

        // Time does not bring the free ones back.
        jdbc.update(
                "UPDATE coach_draft SET created_at = created_at - interval '400 days' WHERE user_id = ?",
                UUID.fromString(player.userId()));
        assertThat(state(player).get("triesLeft").asInt()).isZero();

        // Plus Lite has none of its own.
        give(player, "LITE");
        assertThat(state(player).get("renews").asBoolean()).isFalse();
        assertThat(ask(player, Ids.newId(), Map.of()).status()).isEqualTo(402);

        // Plus has, within thirty days: two in the test profile.
        give(player, "PLUS");
        assertThat(state(player).get("triesLeft").asInt()).isEqualTo(2);
        buildTwo(player);
        Reply enough = ask(player, Ids.newId(), Map.of());
        assertThat(enough.status()).isEqualTo(429);
        assertThat(enough.body().get("code").asString()).isEqualTo("no_tries_left");
        JsonNode state = state(player);
        assertThat(state.get("renews").asBoolean()).isTrue();
        assertThat(state.get("triesLeft").asInt()).isZero();
        assertThat(Instant.parse(state.get("nextTryAt").asString()))
                .isBetween(Instant.now().plus(Duration.ofDays(29)), Instant.now().plus(Duration.ofDays(30)));

        // Plus Max has four, of which those two are used.
        give(player, "MAX");
        assertThat(state(player).get("triesLeft").asInt()).isEqualTo(2);
        buildTwo(player);
        assertThat(ask(player, Ids.newId(), Map.of()).status()).isEqualTo(429);

        jdbc.update(
                "UPDATE coach_draft SET created_at = created_at - interval '31 days' WHERE user_id = ?",
                UUID.fromString(player.userId()));
        assertThat(state(player).get("triesLeft").asInt()).isEqualTo(4);
    }

    @Test
    void theNextTryIsWhenFewerThanTheTierAllowsAreLeftInTheWindow() {
        agree(player);
        give(player, "MAX");
        buildTwo(player);
        buildTwo(player);
        // Asked for 5, 10, 15 and 20 days ago.
        jdbc.update("""
                UPDATE coach_draft d SET created_at = now() - n.place * interval '5 days'
                FROM (SELECT id, row_number() OVER (ORDER BY id) AS place FROM coach_draft WHERE user_id = ?) n
                WHERE d.id = n.id""", UUID.fromString(player.userId()));

        assertThat(daysToNextTry()).isEqualTo(10);

        // Down to Plus, which allows two: the one of 10 days ago has to pass as well.
        give(player, "PLUS");
        assertThat(state(player).get("triesLeft").asInt()).isZero();
        assertThat(daysToNextTry()).isEqualTo(20);
    }

    private long daysToNextTry() {
        Instant next = Instant.parse(state(player).get("nextTryAt").asString());
        return Math.round(Duration.between(Instant.now(), next).toHours() / 24.0);
    }

    private void buildTwo(SignedIn user) {
        for (int i = 0; i < 2; i++) {
            UUID id = Ids.newId();
            assertThat(ask(user, id, Map.of()).status()).isEqualTo(200);
            finished(user, id);
        }
    }

    @Test
    void theLastTryIsGivenOutOnceHoweverManyAskTogether() {
        agree(player);
        String wish = unique("wait");
        List<CompletableFuture<Integer>> asked = java.util.stream.IntStream.range(0, 5)
                .mapToObj(i -> CompletableFuture.supplyAsync(
                        () -> ask(player, Ids.newId(), Map.of("wish", wish)).status()))
                .toList();

        assertThat(asked.stream().map(CompletableFuture::join).toList())
                .containsExactlyInAnyOrder(200, 200, 200, 402, 402);
        ai.release(wish);
    }

    @Test
    void sendingTheSameRequestAgainStartsNothingNew() {
        agree(player);
        String wish = unique("wait");
        UUID id = Ids.newId();
        assertThat(ask(player, id, Map.of("wish", wish)).body().get("status").asString())
                .isEqualTo("WORKING");
        assertThat(ask(player, id, Map.of("wish", wish)).status()).isEqualTo(200);
        assertThat(state(player).get("triesLeft").asInt()).isEqualTo(2);
        assertThat(state(player).get("latest").get("status").asString()).isEqualTo("WORKING");
        ai.release(wish);
        assertThat(finished(player, id).get("status").asString()).isEqualTo("READY");
    }

    @Test
    void takingTheAgreementBackRemovesTheTextAndStopsWhatIsBeingBuilt() {
        agree(player);
        UUID done = Ids.newId();
        ask(player, done, Map.of());
        finished(player, done);
        String wish = unique("wait");
        UUID underWay = Ids.newId();
        ask(player, underWay, Map.of("wish", wish));

        Reply withdrawn = api.delete(CONSENT, player.accessToken());
        assertThat(withdrawn.status()).isEqualTo(200);
        assertThat(withdrawn.body().get("consented").asBoolean()).isFalse();
        assertThat(withdrawn.body().has("latest")).isFalse();
        ai.release(wish);

        assertThat(ask(player, Ids.newId(), Map.of()).status()).isEqualTo(403);
        // The answer that came too late was thrown away, and the one that was used stays used.
        await(() -> ai.briefWith(wish) != null);
        assertThat(api.get(draftPath(underWay), player.accessToken())
                        .body()
                        .get("status")
                        .asString())
                .isEqualTo("FAILED");
        assertThat(textsKept(player)).isZero();
        assertThat(state(player).get("triesLeft").asInt()).isEqualTo(2);
    }

    @Test
    void aRequestHasToMakeSense() {
        agree(player);
        for (Map<String, Object> wrong : List.<Map<String, Object>>of(
                Map.of("minutes", 5),
                Map.of("minutes", 500),
                Map.of("goal", "FAME"),
                Map.of("equipment", List.of("SPACESHIP")),
                Map.of("wish", "x".repeat(301)))) {
            assertThat(ask(player, Ids.newId(), wrong).status()).as(wrong.toString()).isEqualTo(400);
        }
        assertThat(state(player).get("triesLeft").asInt()).isEqualTo(3);
    }

    @Test
    void aPurgedAccountLeavesNothingBehind() {
        agree(player);
        UUID id = Ids.newId();
        ask(player, id, Map.of());
        finished(player, id);
        UUID userId = UUID.fromString(player.userId());

        // The event is made up, so the account is still there to ask with.
        transaction.executeWithoutResult(status -> events.publishEvent(new AccountPurged(userId)));

        await(() -> jdbc.queryForObject(
                        """
                        SELECT (SELECT count(*) FROM coach_draft WHERE user_id = ?)
                             + (SELECT count(*) FROM coach_consent WHERE id = ?)""",
                        Integer.class,
                        userId,
                        userId)
                == 0);
    }

    private void agree(SignedIn user) {
        Reply agreed = api.put(CONSENT, Map.of(), user.accessToken());
        assertThat(agreed.status()).isEqualTo(200);
        assertThat(agreed.body().get("consented").asBoolean()).isTrue();
    }

    private JsonNode state(SignedIn user) {
        Reply reply = api.get(COACH, user.accessToken());
        assertThat(reply.status()).isEqualTo(200);
        return reply.body();
    }

    /** Asks for a general workout of 45 minutes with everything, but for what {@code with} says. */
    private Reply ask(SignedIn user, UUID id, Map<String, Object> with) {
        Map<String, Object> request = new HashMap<>(Map.of("goal", "GENERAL", "minutes", 45));
        request.putAll(with);
        return api.put(draftPath(id), request, user.accessToken());
    }

    private static String draftPath(UUID id) {
        return COACH + "/drafts/" + id;
    }

    private JsonNode finished(SignedIn user, UUID id) {
        Supplier<JsonNode> draft = () -> api.get(draftPath(id), user.accessToken()).body();
        await(() -> !draft.get().get("status").asString().equals("WORKING"));
        return draft.get();
    }

    private int textsKept(SignedIn user) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM coach_draft WHERE user_id = ? AND (request IS NOT NULL OR proposal IS NOT NULL)",
                Integer.class,
                UUID.fromString(user.userId()));
    }

    private void give(SignedIn user, String tier) {
        jdbc.update(
                """
                INSERT INTO membership (id, granted_tier, granted_until, granted_by, granted_at)
                VALUES (?, ?, now() + interval '90 days', ?, now())
                ON CONFLICT (id) DO UPDATE SET granted_tier = excluded.granted_tier""",
                UUID.fromString(user.userId()),
                tier,
                UUID.fromString(user.userId()));
    }

    private void finishBenchPress(Instant finishedAt) {
        Instant startedAt = finishedAt.minus(Duration.ofMinutes(10));
        List<Map<String, Object>> sets = List.of(
                set(startedAt.plusSeconds(120)), set(startedAt.plusSeconds(300)));
        assertThat(api.put(
                                "/api/v1/workouts/" + Ids.newId(),
                                Map.of(
                                        "startedAt", startedAt.toString(),
                                        "finishedAt", finishedAt.toString(),
                                        "sets", sets),
                                player.accessToken())
                        .status())
                .isEqualTo(200);
    }

    private Map<String, Object> set(Instant at) {
        return Map.of(
                "id", Ids.newId().toString(),
                "exerciseId", idOf("bench-press"),
                "reps", 8,
                "weightKg", 57.5,
                "performedAt", at.toString());
    }

    private String idOf(String slug) {
        return exercises.available().stream()
                .filter(choice -> choice.slug().equals(slug))
                .findFirst()
                .orElseThrow()
                .id()
                .toString();
    }

    /** A wish no other test has, to find what the AI was told by. */
    private static String unique(String wish) {
        return wish + " " + UUID.randomUUID();
    }

    private static void await(Supplier<Boolean> condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        while (!condition.get()) {
            assertThat(Instant.now()).as("gave up waiting").isBefore(deadline);
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }
}

package com.heroweight.operations;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.operations.checks.CheckRunner;
import com.heroweight.operations.checks.DataCheck;
import com.heroweight.operations.checks.DataChecks;
import com.heroweight.platform.Ids;
import com.heroweight.platform.jobs.JobRunner;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * The service looking at itself: the data health checks find the gaps they are there to find and
 * nothing else, a job's run is written down whether it worked or not, and the numbers reach the
 * metrics. Every test breaks something by hand, the way a lost event would, and puts it right
 * again, because the tests share one database.
 */
@ApiIntegrationTest
class OperationsApiTests {

    // Named in the test profile's heroweight.identity.admin-emails.
    private static final String ADMIN_EMAIL = "boss@example.com";

    private static final String FAILED_PAYOUT = "event_publication where status = 'FAILED' and listener_id like"
            + " '%progression%' and serialized_event like '%' || ? || '%'";

    /** More than any test database holds, so a check hands over everything it finds. */
    private static final int ALL = 100_000;

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    CheckRunner checks;

    @Autowired
    JobRunner jobs;

    TestApi api;
    SignedIn player;
    SignedIn admin;
    String benchPress;

    @BeforeEach
    void setUp() {
        // The checks follow a workout only from the moment the later module's migration ran, and
        // in a test database that was a minute ago. The tests need gaps that are hours old, so
        // the migrations are made to have run yesterday.
        jdbc.update("update flyway_schema_history set installed_on = installed_on - interval '1 day'"
                + " where installed_on > now() - interval '12 hours'");
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
        admin = admin();
        for (JsonNode exercise : api.get("/api/v1/exercises", player.accessToken()).body()) {
            if (exercise.get("slug").asString().equals("bench-press")) {
                benchPress = exercise.get("id").asString();
            }
        }
    }

    @Test
    void onlyAnAdminSeesHowTheServiceIsDoing() {
        assertThat(api.get("/api/v1/admin/operations", null).status()).isEqualTo(401);
        assertThat(api.get("/api/v1/admin/operations", player.accessToken()).status())
                .isEqualTo(403);
        assertThat(api.post("/api/v1/admin/operations/checks", null, player.accessToken())
                        .status())
                .isEqualTo(403);
    }

    @Test
    void everyCheckRunsAndIsListedWithWhatItFound() {
        Reply ran = api.post("/api/v1/admin/operations/checks", null, admin.accessToken());

        assertThat(ran.status()).isEqualTo(200);
        assertThat(ran.body().get("checks"))
                .extracting(check -> check.get("name").asString())
                .containsExactlyElementsOf(
                        DataChecks.all().stream().map(DataCheck::name).toList());
        for (JsonNode check : ran.body().get("checks")) {
            // Whatever other tests left behind, a check that cannot run is a broken check.
            assertThat(check.get("status").asString())
                    .as(check.get("name").asString())
                    .isIn("OK", "FAILING");
            assertThat(check.get("holds").asString()).endsWith(".");
            assertThat(check.has("checkedAt")).isTrue();
            assertThat(check.has("error")).isFalse();
        }

        Reply read = api.get("/api/v1/admin/operations", admin.accessToken());
        assertThat(read.status()).isEqualTo(200);
        assertThat(read.body().get("checks")).hasSameSizeAs(ran.body().get("checks"));
        assertThat(read.body().get("databaseBytes").asLong()).isPositive();
        assertThat(read.body().get("accounts").asLong()).isGreaterThanOrEqualTo(2);
        assertThat(read.body().get("events").has("waiting")).isTrue();
        assertThat(read.body().get("reviews").has("open")).isTrue();
    }

    @Test
    void xpThatDoesNotAddUpIsFound() {
        finishWorkout();
        await(() -> totalXp() == 200);
        assertThat(found("ledger-adds-up")).isEmpty();

        // What a total changed without its ledger row looks like.
        jdbc.update("update player_progress set total_xp = total_xp + 7 where user_id = ?", playerId());
        jdbc.update("update skill_progress set xp = xp - 3 where user_id = ?", playerId());
        try {
            assertThat(found("ledger-adds-up"))
                    .containsExactlyInAnyOrder(
                            "player " + player.userId() + ": the ledger adds up to 200 XP, the total kept is 207",
                            "player " + player.userId()
                                    + ", PUSH: the ledger adds up to 200 XP, the total kept is 197");

            // Running the checks keeps the finding, with the moment it was first seen.
            JsonNode check = check(api.post("/api/v1/admin/operations/checks", null, admin.accessToken()));
            assertThat(check.get("status").asString()).isEqualTo("FAILING");
            assertThat(check.get("violations").asLong()).isGreaterThanOrEqualTo(2);
            assertThat(check.get("examples")).isNotEmpty();
            String since = check.get("failingSince").asString();
            assertThat(check(api.post("/api/v1/admin/operations/checks", null, admin.accessToken()))
                            .get("failingSince")
                            .asString())
                    .isEqualTo(since);
        } finally {
            jdbc.update("update player_progress set total_xp = total_xp - 7 where user_id = ?", playerId());
            jdbc.update("update skill_progress set xp = xp + 3 where user_id = ?", playerId());
        }
        assertThat(found("ledger-adds-up")).isEmpty();
    }

    @Test
    void aWorkoutTheNextModuleNeverHeardOfIsFoundOnceItHadItsTime() {
        String workout = finishWorkout();
        await(() -> totalXp() == 200);
        // Quests and records hear of a workout from other listeners than the ledger does.
        await(() -> count("quest_activity where id = ?::uuid", workout) == 1
                && count("record_workout where id = ?::uuid and status = 'STANDING'", workout) == 1);
        UUID id = UUID.fromString(workout);

        // Integrity's row is gone, as if it had never heard of the workout. It is minutes old, so
        // nothing is said yet: the event could still be on its way.
        Map<String, Object> assessment = jdbc.queryForMap("select * from workout_assessment where id = ?", id);
        jdbc.update("delete from workout_assessment where id = ?", id);
        try {
            assertThat(found("workouts-assessed", workout)).isEmpty();

            jdbc.update("update workout set updated_at = now() - interval '2 hours' where id = ?", id);
            assertThat(found("workouts-assessed", workout))
                    .containsExactly("workout " + workout + " of player " + player.userId() + " was never assessed");
        } finally {
            jdbc.update(
                    "insert into workout_assessment (id, user_id, status, logging, occurred_at, set_count, volume_kg,"
                            + " rules_version, assessed_at) values (?, ?, ?, ?, ?, ?, ?, ?, now() - interval '2 hours')",
                    id,
                    assessment.get("user_id"),
                    assessment.get("status"),
                    assessment.get("logging"),
                    assessment.get("occurred_at"),
                    assessment.get("set_count"),
                    assessment.get("volume_kg"),
                    assessment.get("rules_version"));
        }
        assertThat(found("workouts-assessed", workout)).isEmpty();
        assertThat(found("workouts-settled", workout)).isEmpty();

        // The same one step further on: assessed, and the ledger and quests know nothing of it.
        jdbc.update("delete from xp_event where source_id = ?", id);
        jdbc.update("delete from quest_activity where id = ?", id);
        jdbc.update("update player_progress set total_xp = 0 where user_id = ?", playerId());
        jdbc.update("update skill_progress set xp = 0 where user_id = ?", playerId());
        assertThat(found("workouts-settled", workout))
                .containsExactlyInAnyOrder(
                        "workout " + workout + " was assessed and has no row in the ledger",
                        "workout " + workout + " was assessed and quests never heard of it");

        // The workout goes, and only training hears of it.
        jdbc.update("delete from workout where id = ?", id);
        jdbc.update("update record_workout set updated_at = now() - interval '2 hours' where id = ?", id);
        assertThat(found("deleted-workouts-forgotten", workout))
                .containsExactlyInAnyOrder(
                        "workout " + workout + " is gone and integrity still counts it",
                        "workout " + workout + " is gone and records still count it");

        jdbc.update("delete from workout_assessment where id = ?", id);
        jdbc.update("delete from record_workout where id = ?", id);
        assertThat(found("deleted-workouts-forgotten", workout)).isEmpty();
        assertThat(found("workouts-settled", workout)).isEmpty();
    }

    @Test
    void whatIsLeftOfAnAccountThatIsGoneIsFound() {
        UUID gone = Ids.newId();
        jdbc.update("insert into social_player (id, private_account, updated_at) values (?, true, now())", gone);
        jdbc.update(
                "insert into notification (id, user_id, kind, actor_id, text, target, dedupe_key, created_at)"
                        + " values (?, ?, 'NEW_FOLLOWER', ?, 'Somebody follows you.', 'PLAYER', ?, now())",
                Ids.newId(),
                playerId(),
                gone,
                "test:" + gone);
        try {
            assertThat(checks.find("erased-accounts-forgotten", ALL).stream()
                            .filter(ref -> ref.contains(gone.toString())))
                    .containsExactlyInAnyOrder(
                            "account " + gone + " is gone and social_player still has 1 of its rows (id)",
                            "account " + gone + " is gone and notification still has 1 of its rows (actor_id)");
        } finally {
            jdbc.update("delete from social_player where id = ?", gone);
            jdbc.update("delete from notification where actor_id = ?", gone);
        }
        assertThat(checks.find("erased-accounts-forgotten", ALL)).noneMatch(ref -> ref.contains(gone.toString()));
    }

    @Test
    void everyColumnThatNamesAnAccountIsWatchedForWhatAnErasedAccountLeaves() {
        // Identity's own tables point at the account with a foreign key and go with it. Every
        // other module keeps the id without one, and has to erase its rows when it hears.
        List<String> columns = jdbc.queryForList(
                """
                select c.table_name || '.' || c.column_name
                from information_schema.columns c
                where c.table_schema = 'public'
                  and (c.column_name like '%user_id'
                       or c.column_name in ('follower_id', 'followee_id', 'blocker_id', 'blocked_id', 'actor_id',
                                            'reporter_id'))
                  and not exists (select 1
                                  from information_schema.key_column_usage k
                                  join information_schema.table_constraints t
                                    on t.constraint_name = k.constraint_name and t.table_schema = k.table_schema
                                  where t.constraint_type = 'FOREIGN KEY'
                                    and k.table_schema = 'public'
                                    and k.table_name = c.table_name
                                    and k.column_name = c.column_name)
                """,
                String.class);

        assertThat(columns).hasSizeGreaterThan(25);
        assertThat(DataChecks.accountColumns()).containsAll(columns);
    }

    @Test
    void anEventNobodyHandledForADayIsFoundAndCounted() {
        // The ledger is out of reach for a moment, so the payout of this workout fails.
        jdbc.execute("alter table xp_event rename to xp_event_away");
        String workout;
        try {
            workout = finishWorkout();
            await(() -> count(FAILED_PAYOUT, workout) == 1);
            // A failed event is not found while it is still retried.
            assertThat(checks.find("events-handled", ALL)).noneMatch(ref -> ref.contains("WorkoutAssessed for progression"));
            // Two days on it is no longer retried, and it is for a person to look at. The date is
            // moved while the ledger is still away, so that no retry gets to it first.
            jdbc.update(
                    "update event_publication set publication_date = now() - interval '2 days' where id in (select id from "
                            + FAILED_PAYOUT + ")",
                    workout);
        } finally {
            jdbc.execute("alter table xp_event_away rename to xp_event");
        }
        UUID event = jdbc.queryForObject("select id from " + FAILED_PAYOUT, UUID.class, workout);
        try {
            assertThat(checks.find("events-handled", ALL).stream().filter(ref -> ref.contains(event.toString())))
                    .singleElement()
                    .asString()
                    .startsWith("WorkoutAssessed for progression, published ");
            JsonNode events = api.get("/api/v1/admin/operations", admin.accessToken())
                    .body()
                    .get("events");
            assertThat(events.get("abandoned").asLong()).isGreaterThanOrEqualTo(1);
            assertThat(events.has("oldestPublishedAt")).isTrue();
            assertThat(api.get("/api/v1/admin/operations", admin.accessToken())
                            .body()
                            .get("healthy")
                            .asBoolean())
                    .isFalse();
        } finally {
            jdbc.update("delete from event_publication where id = ?", event);
            // The workout was never paid, and nothing will pay it now. It leaves with its traces.
            assertThat(api.delete("/api/v1/workouts/" + workout, player.accessToken()).status())
                    .isEqualTo(204);
        }
    }

    @Test
    void aJobsRunIsWrittenDownWhetherItWorkedOrNot() {
        String name = "test-job-" + UUID.randomUUID().toString().substring(0, 8);
        try {
            jobs.run(name, Duration.ofMinutes(5), () -> {});
            JsonNode job = job(name);
            assertThat(job.get("state").asString()).isEqualTo("OK");
            assertThat(job.get("expectedEverySeconds").asLong()).isEqualTo(300);
            assertThat(job.has("lastSucceededAt")).isTrue();
            assertThat(job.has("lastFailedAt")).isFalse();

            // A job that throws does not take the scheduler with it. It is counted and shown.
            jobs.run(name, Duration.ofMinutes(5), () -> {
                throw new IllegalStateException("the thing it needs is away");
            });
            job = job(name);
            assertThat(job.get("state").asString()).isEqualTo("FAILING");
            assertThat(job.get("lastError").asString()).isEqualTo("IllegalStateException: the thing it needs is away");
            assertThat(job.has("lastSucceededAt")).isTrue();

            // The next good run clears it, and what went wrong can still be read.
            jobs.run(name, Duration.ofMinutes(5), () -> {});
            job = job(name);
            assertThat(job.get("state").asString()).isEqualTo("OK");
            assertThat(job.get("lastError").asString()).contains("away");

            // A job nobody has heard from for more than twice its interval is overdue.
            jdbc.update(
                    "update job_run set last_succeeded_at = now() - interval '21 minutes' where job_name = ?", name);
            assertThat(job(name).get("state").asString()).isEqualTo("OVERDUE");
        } finally {
            jdbc.update("delete from job_run where job_name = ?", name);
        }
    }

    @Test
    void theNumbersReachTheMetricsAndOnlyAnAdminReadsThemOnTheApisPort() throws Exception {
        String name = "test-job-" + UUID.randomUUID().toString().substring(0, 8);
        try {
            jobs.run(name, Duration.ofMinutes(5), () -> {});
            api.post("/api/v1/admin/operations/checks", null, admin.accessToken());

            assertThat(metrics(null).statusCode()).isEqualTo(401);
            assertThat(metrics(player.accessToken()).statusCode()).isEqualTo(403);
            // The numbers are read from the database every few seconds in tests, once a minute otherwise.
            await(() -> metrics(admin.accessToken()).body().contains("heroweight_job_expected_interval_seconds{"
                    + "application=\"heroweight-api\",job_name=\"" + name + "\"} 300.0"));
            String metrics = metrics(admin.accessToken()).body();
            assertThat(metrics)
                    .contains("heroweight_data_check_violations{application=\"heroweight-api\",check=\"ledger-adds-up\"}")
                    .contains("heroweight_data_check_last_run_timestamp_seconds{")
                    .contains("heroweight_job_last_success_timestamp_seconds{application=\"heroweight-api\",job_name=\"" + name)
                    .contains("heroweight_job_duration_seconds_count{application=\"heroweight-api\",job_name=\"" + name
                            + "\",outcome=\"success\"} 1")
                    .contains("heroweight_events_unhandled{age=\"abandoned\",application=\"heroweight-api\"}")
                    .contains("heroweight_reviews_open{")
                    .contains("heroweight_database_size_bytes{")
                    .contains("http_server_requests_seconds_count{")
                    // The steps "95% of requests" is worked out from.
                    .contains("http_server_requests_seconds_bucket{")
                    .contains("le=\"0.4\"");
        } finally {
            jdbc.update("delete from job_run where job_name = ?", name);
        }
    }

    private HttpResponse<String> metrics(String accessToken) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/actuator/prometheus"));
        if (accessToken != null) {
            request.header("Authorization", "Bearer " + accessToken);
        }
        try {
            return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    /**
     * What a check finds right now about this test's player, or about the things named. What other
     * tests left behind is theirs.
     */
    private List<String> found(String check, String... ids) {
        return checks.find(check, ALL).stream()
                .filter(ref -> ref.contains(player.userId()) || List.of(ids).stream().anyMatch(ref::contains))
                .toList();
    }

    private JsonNode check(Reply operations) {
        for (JsonNode check : operations.body().get("checks")) {
            if (check.get("name").asString().equals("ledger-adds-up")) {
                return check;
            }
        }
        throw new AssertionError("no such check");
    }

    private JsonNode job(String name) {
        for (JsonNode job : api.get("/api/v1/admin/operations", admin.accessToken()).body().get("jobs")) {
            if (job.get("name").asString().equals(name)) {
                return job;
            }
        }
        throw new AssertionError("no job called " + name);
    }

    private UUID playerId() {
        return UUID.fromString(player.userId());
    }

    /** Two sets of bench press an hour ago, two minutes apart: 200 XP. */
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

    private SignedIn admin() {
        try {
            return api.login(ADMIN_EMAIL, TestApi.PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(ADMIN_EMAIL);
        }
    }

    private int count(String tableAndWhere, String id) {
        return jdbc.queryForObject("select count(*) from " + tableAndWhere, Integer.class, id);
    }

    private static void await(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(8));
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("still not true after 8 seconds");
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

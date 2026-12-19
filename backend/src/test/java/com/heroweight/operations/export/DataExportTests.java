package com.heroweight.operations.export;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.operations.checks.DataChecks;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * The export of a player's data: it holds what every module keeps about the account, nothing of
 * anybody else's, and no secret. The first test is the one that keeps it whole as tables are
 * added.
 */
@ApiIntegrationTest
class DataExportTests {

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    TestApi api;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
    }

    @Test
    void everyColumnThatNamesAnAccountIsExportedOrSaysWhyNot() {
        // The columns the health check for erased accounts watches, which a test of its own
        // compares with the schema, and the ones that point at the account with a foreign key.
        Set<String> columns = new HashSet<>(DataChecks.accountColumns());
        columns.add("app_user.id");
        columns.addAll(jdbc.queryForList(
                """
                select k.table_name || '.' || k.column_name
                from information_schema.table_constraints t
                join information_schema.key_column_usage k
                  on k.constraint_name = t.constraint_name and k.table_schema = t.table_schema
                join information_schema.constraint_column_usage u
                  on u.constraint_name = t.constraint_name and u.table_schema = t.table_schema
                where t.constraint_type = 'FOREIGN KEY' and t.table_schema = 'public' and u.table_name = 'app_user'
                """,
                String.class));
        assertThat(columns).hasSizeGreaterThan(35);

        Set<String> covered = new HashSet<>();
        ExportPlan.PARTS.forEach(part -> covered.addAll(part.covers()));

        assertThat(covered).doesNotContainAnyElementsOf(ExportPlan.NOT_EXPORTED.keySet());
        Set<String> accountedFor = new HashSet<>(covered);
        accountedFor.addAll(ExportPlan.NOT_EXPORTED.keySet());
        assertThat(accountedFor).containsExactlyInAnyOrderElementsOf(columns);
        assertThat(ExportPlan.PARTS).extracting(ExportPlan.Part::name).doesNotHaveDuplicates();
    }

    @Test
    void aColumnThatHoldsASecretIsHiddenByThePartThatReadsItsTable() {
        // A part hands out whole rows, so a secret added to a table later would go out with them.
        List<Map<String, Object>> secrets = jdbc.queryForList(
                """
                select table_name, column_name
                from information_schema.columns
                where table_schema = 'public' and column_name ~ '(hash|secret|password)'
                """);
        assertThat(secrets).isNotEmpty();

        for (Map<String, Object> secret : secrets) {
            String table = (String) secret.get("table_name");
            String column = (String) secret.get("column_name");
            assertThat(ExportPlan.PARTS)
                    .filteredOn(part -> part.sql().matches("(?s).*\\b" + table + "\\b.*"))
                    .as("every part that reads %s leaves out %s", table, column)
                    .allMatch(part -> part.sql().contains("- '" + column + "'"));
        }
    }

    @Test
    void theExportHoldsWhatEveryModuleKeepsAboutThePlayer() {
        String email = newEmail();
        SignedIn player = api.register(email);
        String username = "exp_" + Ids.newId().toString().substring(24);
        api.patch("/api/v1/me", Map.of("username", username, "timeZone", "Europe/Stockholm"), player.accessToken());
        api.put("/api/v1/me/bodyweight", Map.of("kg", 77.5, "consent", true), player.accessToken());
        String workout = finishWorkout(player);
        await(() -> api.get("/api/v1/progression", player.accessToken()).body().get("totalXp").asLong() > 0);
        await(() -> api.get("/api/v1/records", player.accessToken()).body().size() > 0);

        Reply reply = api.get("/api/v1/me/export", player.accessToken());

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.headers().firstValue("Content-Disposition").orElseThrow())
                .startsWith("attachment; filename=\"heroweight-data-")
                .endsWith(".json\"");
        JsonNode export = reply.body();
        assertThat(export.get("accountId").asString()).isEqualTo(player.userId());
        assertThat(export.get("about").asString()).isNotBlank();
        JsonNode data = export.get("data");
        assertThat(data.propertyNames())
                .containsExactlyElementsOf(
                        ExportPlan.PARTS.stream().map(ExportPlan.Part::name).toList());

        JsonNode account = data.get("account").get(0);
        assertThat(account.get("email").asString()).isEqualTo(email);
        assertThat(account.get("username").asString()).isEqualTo(username);
        assertThat(account.get("time_zone").asString()).isEqualTo("Europe/Stockholm");
        assertThat(account.get("bodyweight_kg").asDouble()).isEqualTo(77.5);
        assertThat(account.has("age_confirmed_at")).isTrue();
        assertThat(account.has("terms_version")).isTrue();
        assertThat(data.get("devices")).hasSize(1);

        JsonNode logged = data.get("workouts").get(0);
        assertThat(logged.get("id").asString()).isEqualTo(workout);
        assertThat(logged.get("sets")).hasSize(2);
        assertThat(logged.get("sets").get(0).get("exercise").asString()).isEqualTo("Bench Press");
        assertThat(logged.get("sets").get(0).get("weight_kg").asInt()).isEqualTo(60);
        assertThat(data.get("xp")).isNotEmpty();
        assertThat(data.get("xpTotal").get(0).get("total_xp").asLong()).isPositive();
        assertThat(data.get("workoutAssessments")).hasSize(1);
        assertThat(data.get("questWorkouts")).hasSize(1);
        assertThat(data.get("recordWorkouts")).hasSize(1);
        assertThat(export.get("videoFiles")).isEmpty();

        // No secret, in any part, under any name.
        String everything = reply.body().toString();
        assertThat(everything).doesNotContain("password_hash").doesNotContain("token_hash");
        String passwordHash = jdbc.queryForObject("select password_hash from app_user where email = ?", String.class, email);
        assertThat(everything).doesNotContain(passwordHash);
    }

    @Test
    void theExportHoldsNothingOfAnotherPlayer() {
        SignedIn ada = api.register(newEmail());
        SignedIn ben = api.register(newEmail());
        String adasWorkout = finishWorkout(ada);
        finishWorkout(ben);

        String bens = api.get("/api/v1/me/export", ben.accessToken()).body().toString();

        assertThat(bens).contains(ben.userId()).doesNotContain(ada.userId()).doesNotContain(adasWorkout);
        assertThat(api.get("/api/v1/me/export", null).status()).isEqualTo(401);
    }

    private String finishWorkout(SignedIn player) {
        String benchPress = null;
        for (JsonNode exercise : api.get("/api/v1/exercises", player.accessToken()).body()) {
            if (exercise.get("slug").asString().equals("bench-press")) {
                benchPress = exercise.get("id").asString();
            }
        }
        Instant finishedAt = Instant.now().minus(Duration.ofMinutes(5));
        Instant startedAt = finishedAt.minus(Duration.ofMinutes(30));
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

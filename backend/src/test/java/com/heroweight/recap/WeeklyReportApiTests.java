package com.heroweight.recap;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.platform.Ids;
import com.heroweight.recap.weekly.WeeklyReportJob;
import com.heroweight.recap.weekly.WeeklyReports;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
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
 * The weekly report as the app asks for it. A workout has to have ended recently to be paid, so the
 * sessions of last week are sent as ones of today and then moved there, with their XP, and the report
 * is told of them as the listener would be.
 */
@ApiIntegrationTest
class WeeklyReportApiTests {

    private static final String REVIEWER_EMAIL = "reviewer@example.com";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    WeeklyReports reports;

    @Autowired
    WeeklyReportJob job;

    TestApi api;
    SignedIn player;
    String bench;
    ZoneId zone;
    LocalDate today;
    LocalDate monday;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
        for (JsonNode exercise : api.get("/api/v1/exercises", player.accessToken()).body()) {
            if (exercise.get("slug").asString().equals("bench-press")) {
                bench = exercise.get("id").asString();
            }
        }
        // Where it is midday, so that no test runs across a midnight, and the report of last week is
        // written by now, also on a Monday.
        int hour = Instant.now().atOffset(ZoneOffset.UTC).getHour();
        int offset = 12 - hour;
        zone = ZoneId.of(offset == 0 ? "Etc/GMT" : "Etc/GMT" + (offset > 0 ? "-" + offset : "+" + -offset));
        today = LocalDate.now(zone);
        monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        assertThat(api.patch("/api/v1/me", Map.of("timeZone", zone.getId()), player.accessToken())
                        .status())
                .isEqualTo(200);
    }

    @Test
    void aSessionGivesItsWeekAReportOnTheMondayAfter() {
        train(60);
        await(() -> count("select count(*) from weekly_report where user_id = ?::uuid", player.userId()) == 1);

        Instant readyAt = monday.plusWeeks(1).atTime(8, 0).atZone(zone).toInstant();
        assertThat(jdbc.queryForObject(
                        "select due_at from weekly_report where user_id = ?::uuid", Timestamp.class, player.userId())
                .toInstant())
                .isEqualTo(readyAt);
        JsonNode archive = get("/api/v1/weekly-reports").body();
        assertThat(archive.get("reports")).isEmpty();
        assertThat(archive.get("coming").get("from").asString()).isEqualTo(monday.toString());
        assertThat(archive.get("coming").get("to").asString()).isEqualTo(monday.plusDays(6).toString());
        assertThat(Instant.parse(archive.get("coming").get("readyAt").asString())).isEqualTo(readyAt);
    }

    @Test
    void lastWeekIsReportedAndToldOnce() {
        String tuesday = lastWeek(1, 60);
        String thursday = lastWeek(3, 65);
        job.run();

        JsonNode archive = get("/api/v1/weekly-reports").body();
        assertThat(archive.get("reports")).hasSize(1);
        JsonNode summary = archive.get("reports").get(0);
        assertThat(summary.get("from").asString()).isEqualTo(monday.minusWeeks(1).toString());
        assertThat(summary.get("to").asString()).isEqualTo(monday.minusDays(1).toString());
        assertThat(summary.get("sessions").asInt()).isEqualTo(2);
        long paid = count(
                "select coalesce(sum(amount), 0) from xp_event where user_id = ?::uuid and kind <> 'HOLD'"
                        + " and source_type = 'WORKOUT'",
                player.userId());
        assertThat(summary.get("xp").asLong()).isPositive().isEqualTo(paid);

        String id = summary.get("id").asString();
        JsonNode report = get("/api/v1/weekly-reports/" + id).body();
        assertThat(report.get("first").asBoolean()).isTrue();
        assertThat(report.get("sessions"))
                .extracting(session -> session.get("workoutId").asString())
                .containsExactly(tuesday, thursday);
        assertThat(report.get("counts").get(0).get("count").asString()).isEqualTo("SESSIONS");
        assertThat(report.get("counts").get(0).get("value").asInt()).isEqualTo(2);
        assertThat(report.get("xp").get("total").asLong()).isEqualTo(paid);
        assertThat(report.get("records"))
                .extracting(record -> record.get("text").asString())
                .contains("Bench Press: 65 kg for 5 reps, up from 60 kg");
        assertThat(report.get("records").get(0).get("workoutId").asString()).isEqualTo(thursday);
        // What it is compared with is a part of Plus.
        assertThat(report.has("insights")).isFalse();

        await(() -> told().size() == 1);
        assertThat(told()).containsExactly(id);
        // Written again, it is not told again.
        reports.trained(UUID.fromString(player.userId()), Instant.now().minus(Duration.ofDays(7)));
        job.run();
        assertThat(told()).containsExactly(id);
    }

    @Test
    void membersSeeTheWeekNextToTheOnesBefore() {
        lastWeek(1, 60);
        job.run();
        String id = get("/api/v1/weekly-reports").body().get("reports").get(0).get("id").asString();

        givePlus();
        JsonNode insights = get("/api/v1/weekly-reports/" + id).body().get("insights");
        assertThat(insights.get("averagesFrom").asString())
                .isEqualTo(monday.minusWeeks(1).plusWeeks(4).toString());
        // The first week has nothing before it.
        assertThat(insights.get("comparisons")).allSatisfy(comparison -> {
            assertThat(comparison.has("lastWeek")).isFalse();
            assertThat(comparison.has("average")).isFalse();
        });
        JsonNode chest = insights.get("muscles").get(0);
        assertThat(chest.get("muscle").asString()).isEqualTo("CHEST");
        assertThat(chest.get("directSets").asInt()).isEqualTo(2);
        assertThat(insights.get("weeks")).singleElement().satisfies(week -> assertThat(
                        week.get("days").asInt())
                .isEqualTo(1));
        assertThat(insights.get("milestones").get("xpToNextLevel").asLong()).isPositive();

        endPlus();
        assertThat(get("/api/v1/weekly-reports/" + id).body().has("insights")).isFalse();
    }

    @Test
    void aDeletedSessionTakesItsPartOfTheReportAlong() {
        String tuesday = lastWeek(1, 60);
        String thursday = lastWeek(3, 65);
        job.run();
        String id = get("/api/v1/weekly-reports").body().get("reports").get(0).get("id").asString();

        delete(thursday);
        job.run();
        JsonNode report = get("/api/v1/weekly-reports/" + id).body();
        assertThat(report.get("sessions")).singleElement().satisfies(session -> assertThat(
                        session.get("workoutId").asString())
                .isEqualTo(tuesday));
        assertThat(report.get("records")).isEmpty();

        // With nothing left the report is gone, and the week keeps its row for a correction to come.
        delete(tuesday);
        job.run();
        assertThat(get("/api/v1/weekly-reports/" + id).code()).isEqualTo("report_not_found");
        assertThat(get("/api/v1/weekly-reports").body().get("reports")).isEmpty();
        await(() -> told().size() == 1);
        assertThat(told()).containsExactly(id);
    }

    @Test
    void aReportIsItsPlayersAlone() {
        lastWeek(1, 60);
        job.run();
        String id = get("/api/v1/weekly-reports").body().get("reports").get(0).get("id").asString();

        SignedIn other = api.register(newEmail());
        assertThat(api.get("/api/v1/weekly-reports/" + id, other.accessToken()).code())
                .isEqualTo("report_not_found");
        assertThat(api.get("/api/v1/weekly-reports", other.accessToken()).body().get("reports"))
                .isEmpty();
        assertThat(api.get("/api/v1/weekly-reports/" + id, null).status()).isEqualTo(401);
        assertThat(get("/api/v1/weekly-reports/" + Ids.newId()).code()).isEqualTo("report_not_found");
    }

    @Test
    void thePushOfTheReportsIsSwitchedOnItsOwn() {
        String path = "/api/v1/notifications/settings";
        assertThat(get(path).body().get("reports").asBoolean()).isTrue();

        Map<String, Object> off = new HashMap<>(Map.of(
                "follows", true, "reactions", true, "comments", true, "rewards", true, "reviews", true));
        off.put("reports", false);
        assertThat(api.put(path, off, player.accessToken()).body().get("reports").asBoolean())
                .isFalse();
        // An app from before there were reports leaves the switch as it is.
        off.remove("reports");
        off.put("follows", false);
        JsonNode kept = api.put(path, off, player.accessToken()).body();
        assertThat(kept.get("follows").asBoolean()).isFalse();
        assertThat(kept.get("reports").asBoolean()).isFalse();
    }

    /** Ids of the reports the player was told of. */
    private List<String> told() {
        return jdbc.queryForList(
                "select target_id::text from notification where user_id = ?::uuid and kind = 'WEEKLY_REPORT'"
                        + " and target = 'WEEKLY_REPORT'",
                String.class,
                player.userId());
    }

    /** A session of last week, on this day of it (0 is Monday): five reps of bench press, twice. */
    private String lastWeek(int day, int weightKg) {
        String id = train(weightKg);
        Instant at = monday.minusWeeks(1).plusDays(day).atTime(11, 30).atZone(zone).toInstant();
        jdbc.update("update record_workout set occurred_at = ? where id = ?::uuid", Timestamp.from(at), id);
        jdbc.update("update xp_event set occurred_at = ? where source_id = ?::uuid", Timestamp.from(at), id);
        reports.trained(UUID.fromString(player.userId()), at);
        return id;
    }

    /** Sends a workout that ended a moment ago, and waits until records count it and it was paid. */
    private String train(int weightKg) {
        Instant finishedAt = Instant.now().minus(Duration.ofMinutes(5));
        Instant startedAt = finishedAt.minus(Duration.ofMinutes(8));
        List<Map<String, Object>> sets = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            sets.add(Map.of(
                    "id", Ids.newId().toString(),
                    "exerciseId", bench,
                    "reps", 5,
                    "weightKg", weightKg,
                    "performedAt", startedAt.plusSeconds((i + 1) * 120L).toString()));
        }
        String id = Ids.newId().toString();
        assertThat(api.put(
                                "/api/v1/workouts/" + id,
                                Map.of("startedAt", startedAt.toString(), "finishedAt", finishedAt.toString(), "sets", sets),
                                player.accessToken())
                        .status())
                .isEqualTo(200);
        await(() -> count(
                                "select count(*) from record_workout where id = ?::uuid and status = 'STANDING'"
                                        + " and marks is not null",
                                id)
                        == 1
                && count("select count(*) from xp_event where source_id = ?::uuid", id) > 0
                && count("select count(*) from weekly_report where user_id = ?::uuid", player.userId()) > 0);
        return id;
    }

    /** Deletes a session, and waits until records and the reports heard of it. */
    private void delete(String workoutId) {
        assertThat(api.delete("/api/v1/workouts/" + workoutId, player.accessToken()).status())
                .isEqualTo(204);
        await(() -> count("select count(*) from record_workout where id = ?::uuid and status = 'DELETED'", workoutId)
                        == 1
                && count(
                                "select count(*) from weekly_report where user_id = ?::uuid and starts_at is not null"
                                        + " and due_at is not null",
                                player.userId())
                        == 1);
    }

    private long count(String sql, String id) {
        return jdbc.queryForObject(sql, Long.class, id);
    }

    private Reply get(String path) {
        return api.get(path, player.accessToken());
    }

    private String adminPath() {
        return "/api/v1/admin/memberships/" + player.userId();
    }

    private void givePlus() {
        Map<String, Object> grant = Map.of("tier", "LITE", "until", Instant.now().plus(Duration.ofDays(30)).toString());
        assertThat(api.put(adminPath(), grant, reviewer().accessToken()).status()).isEqualTo(200);
    }

    private void endPlus() {
        assertThat(api.delete(adminPath(), reviewer().accessToken()).status()).isEqualTo(200);
    }

    /** The admin of the tests. Whichever test needs them first signs them up. */
    private SignedIn reviewer() {
        try {
            return api.login(REVIEWER_EMAIL, TestApi.PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(REVIEWER_EMAIL);
        }
    }

    private static void await(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("still not true after 10 seconds");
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

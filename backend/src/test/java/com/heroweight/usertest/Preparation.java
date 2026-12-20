package com.heroweight.usertest;

import com.heroweight.platform.jobs.FailedEventsJob;
import com.heroweight.progression.rules.Rules;
import com.heroweight.recap.weekly.WeeklyReportJob;
import com.heroweight.support.RecordingMailer;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Puts the prepared players into an empty database, through a running service, and looks whether
 * they ended up the way they were promised and the data is sound.
 */
final class Preparation {

    private Preparation() {}

    /**
     * @param port where the service listens
     * @param now when the sitting begins
     * @param zone where the player at the keyboard is
     */
    static Cast run(BeanFactory service, int port, Instant now, ZoneId zone) {
        JdbcTemplate jdbc = service.getBean(JdbcTemplate.class);
        // The data health checks follow a workout only from the moment a module's migration ran.
        // Here the players are older than the database, so the migrations are dated back.
        jdbc.update(
                "update flyway_schema_history set installed_on = ?", Timestamp.from(now.minus(Duration.ofDays(400))));

        Stage stage = new Stage(
                port,
                service.getBean(RecordingMailer.class),
                service.getBean(MovableClock.class),
                jdbc,
                service.getBean(FailedEventsJob.class),
                service.getBean(WeeklyReportJob.class)::run,
                now,
                zone);
        Rules rules = Rules.fromJson(new String(
                PreparationConfiguration.resource("/progression/rules.json"), StandardCharsets.UTF_8));
        Cast cast = new Cast(stage, rules);
        stage.play();

        List<String> wrong = new ArrayList<>(cast.broken());
        Player boss = cast.players().getFirst();
        for (JsonNode check : boss.post("/api/v1/admin/operations/checks", null).get("checks")) {
            if (!check.get("status").asString().equals("OK")) {
                wrong.add("the data health check " + check.get("name").asString() + ": " + check);
            }
        }
        // The jobs of the service that runs next write down their own runs.
        jdbc.update("delete from job_run");
        if (!wrong.isEmpty()) {
            throw new AssertionError("not prepared as promised:\n - " + String.join("\n - ", wrong));
        }
        return cast;
    }
}

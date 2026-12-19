package com.heroweight.operations.status;

import com.heroweight.operations.checks.CheckRunner;
import com.heroweight.operations.config.OperationsProperties;
import com.heroweight.platform.HeroWeightProperties;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Puts together how the service is doing: what the data health checks last found, how the jobs
 * last fared, and a few counts read straight from the tables. It is what the operations screen
 * shows and what the metrics are made of.
 */
@Service
public class Operations {

    private final CheckRunner checks;
    private final JdbcTemplate jdbc;
    private final OperationsProperties settings;
    private final HeroWeightProperties.Events events;
    private final Clock clock;

    Operations(
            CheckRunner checks,
            JdbcTemplate jdbc,
            OperationsProperties settings,
            HeroWeightProperties properties,
            Clock clock) {
        this.checks = checks;
        this.jdbc = jdbc;
        this.settings = settings;
        this.events = properties.events();
        this.clock = clock;
    }

    public Overview overview() {
        Instant now = clock.instant();
        return new Overview(now, checks.latest(), jobs(), events(now), reviews(), databaseBytes(), accounts());
    }

    /** Runs every data health check now, and says how the service is doing afterwards. */
    public Overview check() {
        checks.runAll();
        return overview();
    }

    private List<JobStatus> jobs() {
        return jdbc.query(
                """
                SELECT job_name, expected_every_seconds, last_started_at, last_succeeded_at, last_failed_at,
                       last_error, last_duration_ms, consecutive_failures
                FROM job_run
                ORDER BY job_name
                """,
                (row, n) -> new JobStatus(
                        row.getString("job_name"),
                        Duration.ofSeconds(row.getLong("expected_every_seconds")),
                        row.getTimestamp("last_started_at").toInstant(),
                        instant(row.getTimestamp("last_succeeded_at")),
                        instant(row.getTimestamp("last_failed_at")),
                        row.getString("last_error"),
                        row.getLong("last_duration_ms"),
                        row.getInt("consecutive_failures")));
    }

    private Overview.Events events(Instant now) {
        Timestamp settled = Timestamp.from(now.minus(settings.settleAfter()));
        Timestamp abandoned = Timestamp.from(now.minus(events.giveUpAfter()));
        return jdbc.queryForObject(
                """
                SELECT count(*) FILTER (WHERE publication_date >= ?) AS waiting,
                       count(*) FILTER (WHERE publication_date < ? AND publication_date >= ?) AS late,
                       count(*) FILTER (WHERE publication_date < ?) AS abandoned,
                       min(publication_date) AS oldest
                FROM event_publication
                WHERE completion_date IS NULL
                """,
                (row, n) -> new Overview.Events(
                        row.getLong("waiting"),
                        row.getLong("late"),
                        row.getLong("abandoned"),
                        instant(row.getTimestamp("oldest"))),
                settled,
                settled,
                abandoned,
                abandoned);
    }

    private Overview.Reviews reviews() {
        return jdbc.queryForObject(
                """
                SELECT count(*) AS open,
                       min(opened_at) AS oldest,
                       count(*) FILTER (WHERE kind = 'REPORT') AS reports,
                       min(opened_at) FILTER (WHERE kind = 'REPORT') AS oldest_report
                FROM review
                WHERE status = 'OPEN'
                """,
                (row, n) -> new Overview.Reviews(
                        row.getLong("open"),
                        instant(row.getTimestamp("oldest")),
                        row.getLong("reports"),
                        instant(row.getTimestamp("oldest_report"))));
    }

    private long databaseBytes() {
        return jdbc.queryForObject("SELECT pg_database_size(current_database())", Long.class);
    }

    private long accounts() {
        return jdbc.queryForObject("SELECT count(*) FROM app_user", Long.class);
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}

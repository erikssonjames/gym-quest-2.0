package com.heroweight.platform.jobs;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Runs the body of a scheduled job and writes down how it went. Every job goes through here:
 *
 * <pre>
 * &#64;Scheduled(cron = "...")
 * &#64;SchedulerLock(name = "session-cleanup")
 * public void run() {
 *     jobs.run("session-cleanup", Duration.ofDays(1), () -> { ... });
 * }
 * </pre>
 *
 * <p>The log lines of the run carry the job's name and a run id. A body that throws is logged
 * with those keys and counted; the exception stops here, because nothing above a scheduled method
 * could do more with it. The outcome goes to {@code job_run}, one row per job, which is what the
 * operations screen and the alerts read: a job that fails shows there, and so does one that has
 * stopped running, as a row that grows old.
 */
@Component
public class JobRunner {

    private static final Logger log = LoggerFactory.getLogger(JobRunner.class);

    /** A job that runs every few seconds writes its row this often at most while it is well. */
    private static final Duration WRITE_EVERY = Duration.ofMinutes(1);

    private static final int ERROR_LENGTH = 500;

    private final JdbcTemplate jdbc;
    private final MeterRegistry meters;
    private final Clock clock;

    /** When each job's row was last written with a success. Absent after a failure, so the next success is written. */
    private final Map<String, Instant> written = new ConcurrentHashMap<>();

    JobRunner(JdbcTemplate jdbc, MeterRegistry meters, Clock clock) {
        this.jdbc = jdbc;
        this.meters = meters;
        this.clock = clock;
    }

    /**
     * @param name the job's name, the same as its lock's
     * @param expectedEvery how often the job is scheduled. Twice this without a success counts as overdue.
     */
    public void run(String name, Duration expectedEvery, Runnable body) {
        try (var ignored = JobLogContext.open(name)) {
            Instant startedAt = clock.instant();
            long started = System.nanoTime();
            try {
                body.run();
            } catch (RuntimeException e) {
                Duration took = Duration.ofNanos(System.nanoTime() - started);
                log.error("job failed", e);
                timer(name, "failure").record(took);
                written.remove(name);
                failed(name, expectedEvery, startedAt, took, e);
                return;
            }
            Duration took = Duration.ofNanos(System.nanoTime() - started);
            timer(name, "success").record(took);
            Instant last = written.get(name);
            if (last == null || !startedAt.isBefore(last.plus(WRITE_EVERY))) {
                succeeded(name, expectedEvery, startedAt, took);
                written.put(name, startedAt);
            }
        }
    }

    private Timer timer(String name, String outcome) {
        return Timer.builder("heroweight.job.duration")
                .description("How long the runs of a scheduled job took")
                // Not "job": Prometheus keeps that label for the thing it scrapes.
                .tag("job_name", name)
                .tag("outcome", outcome)
                .register(meters);
    }

    private void succeeded(String name, Duration expectedEvery, Instant startedAt, Duration took) {
        record(() -> jdbc.update(
                """
                INSERT INTO job_run (job_name, expected_every_seconds, last_started_at, last_succeeded_at,
                                     last_duration_ms, consecutive_failures)
                VALUES (?, ?, ?, ?, ?, 0)
                ON CONFLICT (job_name) DO UPDATE SET
                    expected_every_seconds = excluded.expected_every_seconds,
                    last_started_at = excluded.last_started_at,
                    last_succeeded_at = excluded.last_succeeded_at,
                    last_duration_ms = excluded.last_duration_ms,
                    consecutive_failures = 0
                """,
                name,
                expectedEvery.toSeconds(),
                Timestamp.from(startedAt),
                Timestamp.from(clock.instant()),
                took.toMillis()));
    }

    private void failed(String name, Duration expectedEvery, Instant startedAt, Duration took, RuntimeException e) {
        String error = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
        record(() -> jdbc.update(
                """
                INSERT INTO job_run (job_name, expected_every_seconds, last_started_at, last_failed_at, last_error,
                                     last_duration_ms, consecutive_failures)
                VALUES (?, ?, ?, ?, ?, ?, 1)
                ON CONFLICT (job_name) DO UPDATE SET
                    expected_every_seconds = excluded.expected_every_seconds,
                    last_started_at = excluded.last_started_at,
                    last_failed_at = excluded.last_failed_at,
                    last_error = excluded.last_error,
                    last_duration_ms = excluded.last_duration_ms,
                    consecutive_failures = job_run.consecutive_failures + 1
                """,
                name,
                expectedEvery.toSeconds(),
                Timestamp.from(startedAt),
                Timestamp.from(clock.instant()),
                error.length() <= ERROR_LENGTH ? error : error.substring(0, ERROR_LENGTH),
                took.toMillis()));
    }

    /** Writing the row down must never be what breaks a job, or hides how it went. */
    private void record(Runnable write) {
        try {
            write.run();
        } catch (RuntimeException e) {
            log.warn("could not record the job run", e);
        }
    }
}

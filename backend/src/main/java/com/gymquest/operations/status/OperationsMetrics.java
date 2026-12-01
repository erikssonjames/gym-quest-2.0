package com.gymquest.operations.status;

import com.gymquest.operations.checks.CheckResult;
import com.gymquest.platform.jobs.JobLogContext;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.MultiGauge;
import io.micrometer.core.instrument.Tags;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.ToDoubleFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The numbers the alerts are made of, as metrics Prometheus reads from {@code /actuator/prometheus}.
 * They are read from the database once a minute and kept, so that being asked for them costs
 * nothing. Every instance of the service keeps its own copy, which is why this takes no lock.
 *
 * <p>A moment in time is given as seconds since 1970, which is what an alert compares with
 * {@code time()}; 0 stands for "never" or "none". {@code docs/operations.md} lists the alerts.
 */
@Component
class OperationsMetrics {

    private static final Logger log = LoggerFactory.getLogger(OperationsMetrics.class);

    private final Operations operations;

    private final MultiGauge checkViolations;
    private final MultiGauge checkErrored;
    private final MultiGauge checkLastRun;
    private final MultiGauge jobLastSuccess;
    private final MultiGauge jobInterval;
    private final MultiGauge jobFailures;

    private final AtomicLong eventsWaiting = new AtomicLong();
    private final AtomicLong eventsLate = new AtomicLong();
    private final AtomicLong eventsAbandoned = new AtomicLong();
    private final AtomicLong reviewsOpen = new AtomicLong();
    private final AtomicLong reviewsOldest = new AtomicLong();
    private final AtomicLong reportsOldest = new AtomicLong();
    private final AtomicLong databaseBytes = new AtomicLong();
    private final AtomicLong accounts = new AtomicLong();

    OperationsMetrics(Operations operations, MeterRegistry meters) {
        this.operations = operations;
        checkViolations = MultiGauge.builder("gymquest.data.check.violations")
                .description("Rows a data health check found that should not exist")
                .register(meters);
        checkErrored = MultiGauge.builder("gymquest.data.check.errored")
                .description("1 when a data health check could not run")
                .register(meters);
        checkLastRun = MultiGauge.builder("gymquest.data.check.last.run.timestamp")
                .description("When a data health check last ran")
                .baseUnit("seconds")
                .register(meters);
        jobLastSuccess = MultiGauge.builder("gymquest.job.last.success.timestamp")
                .description("When a scheduled job last succeeded, 0 when it never has")
                .baseUnit("seconds")
                .register(meters);
        jobInterval = MultiGauge.builder("gymquest.job.expected.interval")
                .description("How often a scheduled job is meant to run")
                .baseUnit("seconds")
                .register(meters);
        jobFailures = MultiGauge.builder("gymquest.job.consecutive.failures")
                .description("Failures of a scheduled job since its last success")
                .register(meters);
        gauge(meters, "gymquest.events.unhandled", "waiting", eventsWaiting);
        gauge(meters, "gymquest.events.unhandled", "late", eventsLate);
        gauge(meters, "gymquest.events.unhandled", "abandoned", eventsAbandoned);
        Gauge.builder("gymquest.reviews.open", reviewsOpen, AtomicLong::get)
                .description("What waits in the review queue")
                .register(meters);
        Gauge.builder("gymquest.reviews.oldest.open.timestamp", reviewsOldest, AtomicLong::get)
                .description("Since when the review that has waited longest waits, 0 when none does")
                .baseUnit("seconds")
                .register(meters);
        Gauge.builder("gymquest.reports.oldest.open.timestamp", reportsOldest, AtomicLong::get)
                .description("Since when the report of a player that has waited longest waits, 0 when none does")
                .baseUnit("seconds")
                .register(meters);
        Gauge.builder("gymquest.database.size", databaseBytes, AtomicLong::get)
                .description("The size of the database")
                .baseUnit("bytes")
                .register(meters);
        Gauge.builder("gymquest.accounts", accounts, AtomicLong::get)
                .description("Accounts that exist")
                .register(meters);
    }

    @Scheduled(
            initialDelayString = "${gymquest.operations.jobs.metrics-initial-delay:PT15S}",
            fixedDelayString = "${gymquest.operations.jobs.metrics-delay:PT1M}")
    public void refresh() {
        try (var ignored = JobLogContext.open("operations-metrics")) {
            Overview overview = operations.overview();
            checkViolations.register(checks(overview, CheckResult::violations), true);
            checkErrored.register(checks(overview, check -> check.status() == CheckResult.Status.ERROR ? 1 : 0), true);
            checkLastRun.register(checks(overview, check -> seconds(check.checkedAt())), true);
            jobLastSuccess.register(jobs(overview, job -> seconds(job.lastSucceededAt())), true);
            jobInterval.register(jobs(overview, job -> job.expectedEvery().toSeconds()), true);
            jobFailures.register(jobs(overview, JobStatus::consecutiveFailures), true);
            eventsWaiting.set(overview.events().waiting());
            eventsLate.set(overview.events().late());
            eventsAbandoned.set(overview.events().abandoned());
            reviewsOpen.set(overview.reviews().open());
            reviewsOldest.set(seconds(overview.reviews().oldestOpenedAt()));
            reportsOldest.set(seconds(overview.reviews().oldestReportOpenedAt()));
            databaseBytes.set(overview.databaseBytes());
            accounts.set(overview.accounts());
        } catch (RuntimeException e) {
            // The numbers stay as they were. An alert on the service being unreachable covers the rest.
            log.warn("could not refresh the operations metrics", e);
        }
    }

    private static void gauge(MeterRegistry meters, String name, String age, AtomicLong value) {
        Gauge.builder(name, value, AtomicLong::get)
                .description("Events between modules that no listener has finished")
                .tag("age", age)
                .register(meters);
    }

    private static List<MultiGauge.Row<?>> checks(Overview overview, ToDoubleFunction<CheckResult> value) {
        return overview.checks().stream()
                .filter(check -> check.checkedAt() != null)
                .<MultiGauge.Row<?>>map(check ->
                        MultiGauge.Row.of(Tags.of("check", check.check().name()), value.applyAsDouble(check)))
                .toList();
    }

    private static List<MultiGauge.Row<?>> jobs(Overview overview, ToDoubleFunction<JobStatus> value) {
        return overview.jobs().stream()
                .<MultiGauge.Row<?>>map(job -> MultiGauge.Row.of(Tags.of("job_name", job.name()), value.applyAsDouble(job)))
                .toList();
    }

    private static long seconds(Instant instant) {
        return instant == null ? 0 : instant.getEpochSecond();
    }
}

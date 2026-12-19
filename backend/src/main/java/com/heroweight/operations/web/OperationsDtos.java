package com.heroweight.operations.web;

import com.heroweight.operations.checks.CheckResult;
import com.heroweight.operations.status.JobStatus;
import com.heroweight.operations.status.Overview;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

/** The response bodies of the operations endpoints. */
final class OperationsDtos {

    private OperationsDtos() {}

    @Schema(name = "Operations", description = "How the service itself is doing.")
    record OperationsResponse(
            @Schema(description = "When this was put together.") @NotNull Instant at,
            @Schema(
                            description = "True when no check finds anything or failed to run, no job fails or is "
                                    + "overdue, and no event is late or abandoned.")
                    @NotNull
                    Boolean healthy,
            @Schema(description = "The data health checks, in a fixed order.") @NotNull List<CheckResponse> checks,
            @Schema(description = "The scheduled jobs that have run at least once, by name.") @NotNull
                    List<JobResponse> jobs,
            @NotNull EventsResponse events,
            @NotNull ReviewsResponse reviews,
            @Schema(description = "The size of the database, in bytes.") @NotNull Long databaseBytes,
            @Schema(description = "How many accounts exist.") @NotNull Long accounts) {

        static OperationsResponse of(Overview overview) {
            List<CheckResponse> checks =
                    overview.checks().stream().map(CheckResponse::of).toList();
            List<JobResponse> jobs = overview.jobs().stream()
                    .map(job -> JobResponse.of(job, overview.at()))
                    .toList();
            boolean healthy = checks.stream()
                            .allMatch(check -> check.status() == CheckResult.Status.OK
                                    || check.status() == CheckResult.Status.NOT_RUN)
                    && jobs.stream().allMatch(job -> job.state() == JobStatus.State.OK)
                    && overview.events().late() == 0
                    && overview.events().abandoned() == 0;
            return new OperationsResponse(
                    overview.at(),
                    healthy,
                    checks,
                    jobs,
                    new EventsResponse(
                            overview.events().waiting(),
                            overview.events().late(),
                            overview.events().abandoned(),
                            overview.events().oldestPublishedAt()),
                    new ReviewsResponse(
                            overview.reviews().open(),
                            overview.reviews().oldestOpenedAt(),
                            overview.reviews().reportsOpen(),
                            overview.reviews().oldestReportOpenedAt()),
                    overview.databaseBytes(),
                    overview.accounts());
        }
    }

    @Schema(
            name = "DataCheck",
            description = "A data health check: a search for rows that should not exist, run once an hour.")
    record CheckResponse(
            @Schema(description = "Names the check, also in the logs and the alerts.") @NotNull String name,
            @Schema(description = "What is true while the check finds nothing, as a sentence to show as it is.")
                    @NotNull
                    String holds,
            @Schema(
                            description = "OK: it ran and found nothing. FAILING: it found rows that should not "
                                    + "exist. ERROR: it could not run; `violations` and `examples` are then those "
                                    + "of its last run that worked. NOT_RUN: it has not run yet.")
                    @NotNull
                    CheckResult.Status status,
            @Schema(description = "How many rows it found.") @NotNull Long violations,
            @Schema(description = "The first few of them, each a sentence to show as it is.") @NotNull
                    List<String> examples,
            @Schema(description = "When it last ran. Missing when it never has.") Instant checkedAt,
            @Schema(description = "Since when it has found something. Missing while it finds nothing.")
                    Instant failingSince,
            @Schema(description = "Why it could not run, as a sentence. Only with ERROR.") String error) {

        static CheckResponse of(CheckResult result) {
            return new CheckResponse(
                    result.check().name(),
                    result.check().holds(),
                    result.status(),
                    result.violations(),
                    result.examples(),
                    result.checkedAt(),
                    result.failingSince(),
                    result.error());
        }
    }

    @Schema(name = "JobRun", description = "How a scheduled job last fared.")
    record JobResponse(
            @NotNull String name,
            @Schema(
                            description = "OK. FAILING: its last run failed. OVERDUE: it has not succeeded for more "
                                    + "than twice its interval, so it fails every time or no longer runs.")
                    @NotNull
                    JobStatus.State state,
            @Schema(description = "How often it is meant to run, in seconds.") @NotNull Long expectedEverySeconds,
            @NotNull Instant lastStartedAt,
            @Schema(description = "Missing when it has never succeeded.") Instant lastSucceededAt,
            @Schema(description = "When it last failed, also after it has recovered. Missing when it never has.")
                    Instant lastFailedAt,
            @Schema(description = "What the last failure was.") String lastError,
            @Schema(description = "How long its last run took, in milliseconds.") @NotNull Long lastDurationMs) {

        static JobResponse of(JobStatus job, Instant now) {
            return new JobResponse(
                    job.name(),
                    job.state(now),
                    job.expectedEvery().toSeconds(),
                    job.lastStartedAt(),
                    job.lastSucceededAt(),
                    job.lastFailedAt(),
                    job.lastError(),
                    job.lastDurationMs());
        }
    }

    @Schema(
            name = "UnhandledEvents",
            description = "Events one module published for another that no listener has finished handling.")
    record EventsResponse(
            @Schema(description = "Published within the last hour: on their way, or being retried.") @NotNull
                    Long waiting,
            @Schema(description = "Unhandled for more than an hour, and still retried.") @NotNull Long late,
            @Schema(description = "Unhandled for more than a day and no longer retried. Somebody has to look.")
                    @NotNull
                    Long abandoned,
            @Schema(description = "When the oldest of them was published. Missing when there is none.")
                    Instant oldestPublishedAt) {}

    @Schema(name = "ReviewQueueSize")
    record ReviewsResponse(
            @Schema(description = "How many things wait for a reviewer.") @NotNull Long open,
            @Schema(description = "Since when the one that has waited longest waits. Missing when none does.")
                    Instant oldestOpenedAt,
            @Schema(description = "How many of them are what one player reported about another.") @NotNull
                    Long reportsOpen,
            @Schema(
                            description = "Since when the report that has waited longest waits. Missing when none "
                                    + "does. A report is promised an answer within a day.")
                    Instant oldestReportOpenedAt) {}
}

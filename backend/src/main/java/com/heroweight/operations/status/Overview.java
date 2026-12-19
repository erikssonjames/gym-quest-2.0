package com.heroweight.operations.status;

import com.heroweight.operations.checks.CheckResult;
import java.time.Instant;
import java.util.List;

/**
 * How the service is doing right now.
 *
 * @param events the events between modules that no listener has finished yet
 * @param reviews what waits in the review queue
 */
public record Overview(
        Instant at,
        List<CheckResult> checks,
        List<JobStatus> jobs,
        Events events,
        Reviews reviews,
        long databaseBytes,
        long accounts) {

    /**
     * @param waiting published a moment ago, or being retried
     * @param late still unhandled after the time the checks allow a module to follow an event
     * @param abandoned older than a day and no longer retried: somebody has to look at them
     * @param oldestPublishedAt when the oldest of them all was published, or null when there is none
     */
    public record Events(long waiting, long late, long abandoned, Instant oldestPublishedAt) {}

    /**
     * @param oldestOpenedAt since when the one that has waited longest waits, or null when none does
     * @param reportsOpen how many of them are what one player reported about another
     * @param oldestReportOpenedAt since when the report that has waited longest waits, or null. A
     *     report is the one kind with a promise on it: answered within a day (docs/decisions/0036).
     */
    public record Reviews(long open, Instant oldestOpenedAt, long reportsOpen, Instant oldestReportOpenedAt) {}
}

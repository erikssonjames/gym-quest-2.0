package com.heroweight.operations.status;

import java.time.Duration;
import java.time.Instant;

/**
 * How a scheduled job last fared, as its row in {@code job_run} says.
 *
 * @param lastError what the last failure was, kept after the job recovered
 * @param consecutiveFailures failures since the last success
 */
public record JobStatus(
        String name,
        Duration expectedEvery,
        Instant lastStartedAt,
        Instant lastSucceededAt,
        Instant lastFailedAt,
        String lastError,
        long lastDurationMs,
        int consecutiveFailures) {

    public enum State {
        OK,
        /** Its last run failed. */
        FAILING,
        /** It has not succeeded for more than twice its interval: it fails every time, or no longer runs. */
        OVERDUE
    }

    /** A job is given twice its interval, and ten minutes for a slow start, before it counts as overdue. */
    public State state(Instant now) {
        Instant since = lastSucceededAt != null ? lastSucceededAt : lastStartedAt;
        if (since.plus(expectedEvery.multipliedBy(2)).plus(Duration.ofMinutes(10)).isBefore(now)) {
            return State.OVERDUE;
        }
        return consecutiveFailures > 0 ? State.FAILING : State.OK;
    }
}

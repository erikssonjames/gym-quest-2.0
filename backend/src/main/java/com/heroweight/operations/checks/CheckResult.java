package com.heroweight.operations.checks;

import java.time.Instant;
import java.util.List;

/**
 * What a data health check last found.
 *
 * @param checkedAt when it last ran, or null when it never has
 * @param violations how many rows it found that should not exist
 * @param examples the first few of them, as sentences
 * @param failingSince since when it has found something without a clean run in between
 * @param error why the check itself could not run, or null. The violations are then the ones of
 *     the last run that worked.
 */
public record CheckResult(
        DataCheck check,
        Instant checkedAt,
        long violations,
        List<String> examples,
        Instant failingSince,
        String error,
        long durationMs) {

    public enum Status {
        /** It ran and found nothing. */
        OK,
        /** It found rows that should not exist. */
        FAILING,
        /** It could not run. */
        ERROR,
        /** It has not run yet. */
        NOT_RUN
    }

    public Status status() {
        if (checkedAt == null) {
            return Status.NOT_RUN;
        }
        if (error != null) {
            return Status.ERROR;
        }
        return violations > 0 ? Status.FAILING : Status.OK;
    }

    static CheckResult notRun(DataCheck check) {
        return new CheckResult(check, null, 0, List.of(), null, null, 0);
    }
}

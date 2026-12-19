package com.heroweight.social.report;

/** What became of a report. */
public enum ReportStatus {
    /** It waits for a reviewer. */
    OPEN,
    /** A reviewer agreed. A post or a comment that was reported is gone. */
    UPHELD,
    /** A reviewer found nothing wrong. */
    DISMISSED,
    /** What was reported went away before anyone decided. */
    CLOSED
}

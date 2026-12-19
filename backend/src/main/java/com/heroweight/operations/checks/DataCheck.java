package com.heroweight.operations.checks;

/**
 * One data health check: a query for rows that should not exist.
 *
 * @param name names the check in the logs, the metrics and the alerts. Never reused for another check.
 * @param holds what is true while the check finds nothing, as a sentence a person reads
 * @param sql selects one column, {@code ref}: a sentence per row that should not be there. It may
 *     use the parameters {@code :settled} (the moment before which every module has had its time
 *     to follow an event), {@code :abandoned} (before which an event is no longer retried),
 *     {@code :overdue} (three hours ago) and {@code :dayAgo} (a day and an hour ago).
 */
public record DataCheck(String name, String holds, String sql) {}

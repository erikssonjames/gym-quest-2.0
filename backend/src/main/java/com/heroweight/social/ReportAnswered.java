package com.heroweight.social;

import java.util.UUID;

/**
 * A reviewer decided about something a player reported. Published once per report, for whoever
 * made it. A report whose subject went away before anybody decided is not answered.
 *
 * @param subject what was reported
 * @param upheld whether the reviewer agreed. Upheld, a post or a comment is gone; a player is
 *     the reviewer's to sanction or not.
 */
public record ReportAnswered(UUID reportId, UUID reporterId, ReportSubject subject, boolean upheld) {}

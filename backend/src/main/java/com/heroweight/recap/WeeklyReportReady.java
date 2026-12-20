package com.heroweight.recap;

import java.time.LocalDate;
import java.util.UUID;

/**
 * The report of the week that just ended can be read. Published once per report, and not for one of a
 * week further back or for a report that was corrected.
 *
 * @param week the Monday the week began with
 * @param xp what the week paid
 */
public record WeeklyReportReady(UUID reportId, UUID userId, LocalDate week, int sessions, long xp) {}

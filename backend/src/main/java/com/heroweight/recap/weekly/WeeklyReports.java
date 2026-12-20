package com.heroweight.recap.weekly;

import com.heroweight.identity.UserDirectory;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import com.heroweight.progression.XpWeeks;
import com.heroweight.quests.RewardWeeks;
import com.heroweight.recap.WeeklyReportReady;
import com.heroweight.recap.config.RecapProperties;
import com.heroweight.records.TrainingWeeks;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The weekly reports: one per player and week that had a session. A week is the player's own, from
 * Monday. It is closed on the Monday after, in the morning where the player is then, and its report is
 * written. From then on the week lies between two fixed moments, and the week before and the week after
 * border on it, so a session is in one report however much its player travels.
 *
 * <p>A report is kept, and worked out again as a whole when something in it may have changed. Because a
 * week is told next to the ones before it, the reports after it are worked out again with it.
 */
@Service
public class WeeklyReports {

    private static final Logger log = LoggerFactory.getLogger(WeeklyReports.class);

    /** As many reports as one answer lists. */
    static final int PAGE_SIZE = 20;

    private static final LocalDate FROM_THE_TOP = LocalDate.of(9999, 1, 1);

    /** A report to read. */
    public record Written(UUID id, LocalDate week, Contents contents) {}

    /** The week that is next to have a report, and when it is written. */
    public record Coming(LocalDate week, Instant readyAt) {}

    /**
     * One stretch of the archive.
     *
     * @param next what to ask for the stretch after it with, or null at the end
     * @param coming null when no session was done since the last week that was closed
     */
    public record Archive(List<Written> reports, LocalDate next, Coming coming) {}

    private final WeeklyReportRepository reports;
    private final TrainingWeeks training;
    private final XpWeeks xp;
    private final RewardWeeks rewards;
    private final UserDirectory users;
    private final RecapProperties properties;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    WeeklyReports(
            WeeklyReportRepository reports,
            TrainingWeeks training,
            XpWeeks xp,
            RewardWeeks rewards,
            UserDirectory users,
            RecapProperties properties,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.reports = reports;
        this.training = training;
        this.xp = xp;
        this.rewards = rewards;
        this.users = users;
        this.properties = properties;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** The player did a session: its week gets a report, or a report that was written already is out of date. */
    @Transactional
    public void trained(UUID userId, Instant at) {
        locks.lock(userId);
        Instant now = clock.instant();
        ZoneId zone = users.timeZoneOf(userId);
        LocalDate week = weekOf(userId, at, zone);
        if (reports.findByUserIdAndWeek(userId, week).isEmpty()) {
            Instant opens = opensAt(week, zone);
            Instant settled = now.plus(properties.settle());
            reports.save(new WeeklyReport(
                    Ids.newId(), userId, week, opens.isAfter(settled) ? opens : settled, now));
        }
        writeAgainFrom(userId, week, now);
    }

    /** A session that was heard of before started or stopped counting. */
    @Transactional
    public void changed(UUID userId, UUID workoutId) {
        locks.lock(userId);
        training.doneAt(userId, workoutId)
                .ifPresent(at -> writeAgainFrom(
                        userId, weekOf(userId, at, users.timeZoneOf(userId)), clock.instant()));
    }

    /** The other modules hear of the same change about now, so the reports wait a little for them. */
    private void writeAgainFrom(UUID userId, LocalDate week, Instant now) {
        reports.findByUserIdAndWeekGreaterThanEqualAndStartsAtIsNotNull(userId, week)
                .forEach(report -> report.due(now.plus(properties.settle()), now));
    }

    /** The reports there is something to do about, the ones that have waited the longest first. */
    @Transactional(readOnly = true)
    public List<WeeklyReportRepository.Due> due() {
        return reports.findDue(clock.instant(), Limit.of(properties.perRun()));
    }

    /** Writes a report that is due. One that is not due any more is left alone. */
    @Transactional
    public void write(WeeklyReportRepository.Due due) {
        locks.lock(due.userId());
        Instant now = clock.instant();
        WeeklyReport report = reports.findById(due.id()).orElse(null);
        if (report == null || report.getDueAt() == null || report.getDueAt().isAfter(now)) {
            return;
        }
        if (!report.isClosed()) {
            ZoneId zone = users.timeZoneOf(report.getUserId());
            Instant opens = opensAt(report.getWeek(), zone);
            if (opens.isAfter(now)) {
                // The player has gone west since, and the week is not over there.
                report.due(opens, now);
                return;
            }
            close(report, zone);
        }
        Contents contents = workOut(report).orElse(null);
        boolean first = contents != null && report.contents().isEmpty();
        report.write(contents, now);
        log.atInfo()
                .addKeyValue("reportId", report.getId())
                .addKeyValue("week", report.getWeek())
                .addKeyValue("empty", contents == null)
                .log("weekly report written");
        if (first && opensAt(report.getWeek().plusWeeks(1), ZoneId.of(report.getTimeZone())).isAfter(now)) {
            publisher.publishEvent(new WeeklyReportReady(
                    report.getId(),
                    report.getUserId(),
                    report.getWeek(),
                    contents.training().sessions().size(),
                    contents.xp().xp()));
        }
    }

    /** Puts a report that could not be written behind the others. */
    @Transactional
    public void postpone(WeeklyReportRepository.Due due) {
        locks.lock(due.userId());
        Instant now = clock.instant();
        reports.findById(due.id()).ifPresent(report -> report.due(now.plus(properties.retryAfter()), now));
    }

    @Transactional(readOnly = true)
    public Archive archive(UUID userId, LocalDate before) {
        // One more than a page, to know whether there is another.
        List<WeeklyReport> found =
                reports.findWritten(userId, before == null ? FROM_THE_TOP : before, Limit.of(PAGE_SIZE + 1));
        boolean more = found.size() > PAGE_SIZE;
        List<WeeklyReport> page = more ? found.subList(0, PAGE_SIZE) : found;
        return new Archive(
                page.stream().map(WeeklyReports::written).toList(),
                more ? page.getLast().getWeek() : null,
                reports.findFirstByUserIdAndStartsAtIsNullOrderByWeek(userId)
                        .map(report -> new Coming(report.getWeek(), report.getDueAt()))
                        .orElse(null));
    }

    @Transactional(readOnly = true)
    public Written read(UUID userId, UUID reportId) {
        return reports.findById(reportId)
                .filter(report -> report.getUserId().equals(userId))
                .filter(report -> report.contents().isPresent())
                .map(WeeklyReports::written)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "report_not_found", "There is no such report, or nothing in it counts."));
    }

    @Transactional
    public void eraseAllOf(UUID userId) {
        reports.deleteByUserId(userId);
    }

    private static Written written(WeeklyReport report) {
        return new Written(report.getId(), report.getWeek(), report.contents().orElseThrow());
    }

    private void close(WeeklyReport report, ZoneId zone) {
        UUID userId = report.getUserId();
        LocalDate week = report.getWeek();
        report.close(
                zone,
                closed(userId, week.minusWeeks(1))
                        .map(WeeklyReport::getEndsAt)
                        .orElseGet(() -> week.atStartOfDay(zone).toInstant()),
                closed(userId, week.plusWeeks(1))
                        .map(WeeklyReport::getStartsAt)
                        .orElseGet(() -> week.plusWeeks(1).atStartOfDay(zone).toInstant()));
    }

    private Optional<Contents> workOut(WeeklyReport report) {
        UUID userId = report.getUserId();
        Instant from = report.getStartsAt();
        Instant to = report.getEndsAt();
        TrainingWeeks.Span week =
                new TrainingWeeks.Span(report.getWeek(), ZoneId.of(report.getTimeZone()), from, to);
        return training.of(userId, week)
                .map(found -> new Contents(
                        found,
                        xp.of(userId, from, to),
                        rewards.of(userId, from, to, report.getWeek().plusDays(6))));
    }

    /**
     * The week a moment belongs to. Where the player is now says which, except next to a week that is
     * closed: that one has its moments, and what lies outside them belongs to its neighbour.
     */
    private LocalDate weekOf(UUID userId, Instant at, ZoneId zone) {
        LocalDate week = LocalDate.ofInstant(at, zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (LocalDate near : List.of(week, week.minusWeeks(1), week.plusWeeks(1))) {
            Optional<WeeklyReport> closed = closed(userId, near);
            if (closed.isPresent()
                    && !at.isBefore(closed.get().getStartsAt())
                    && at.isBefore(closed.get().getEndsAt())) {
                return near;
            }
        }
        return closed(userId, week)
                .map(outside -> at.isBefore(outside.getStartsAt()) ? week.minusWeeks(1) : week.plusWeeks(1))
                .orElse(week);
    }

    private Optional<WeeklyReport> closed(UUID userId, LocalDate week) {
        return reports.findByUserIdAndWeek(userId, week).filter(WeeklyReport::isClosed);
    }

    /** When the report of a week is written: on the Monday after, at an hour people are awake. */
    private Instant opensAt(LocalDate week, ZoneId zone) {
        return week.plusWeeks(1).atTime(properties.readyAt()).atZone(zone).toInstant();
    }
}

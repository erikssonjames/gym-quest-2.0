package com.heroweight.recap.weekly;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One week of one player: first one that waits for its end, then the report of it. The row stays when
 * nothing of the week counts any more, without contents, so that a correction of the correction is the
 * same report again.
 */
@Entity
@Table(name = "weekly_report")
public class WeeklyReport extends AssignedIdEntity {

    private UUID userId;
    private LocalDate week;
    private String timeZone;
    private Instant startsAt;
    private Instant endsAt;

    @JdbcTypeCode(SqlTypes.JSON)
    private String contents;

    private Instant dueAt;
    private Instant madeAt;
    private Instant updatedAt;

    protected WeeklyReport() {}

    /** A week that has a session in it and is not over. */
    public WeeklyReport(UUID id, UUID userId, LocalDate week, Instant dueAt, Instant now) {
        super(id);
        this.userId = userId;
        this.week = week;
        this.dueAt = dueAt;
        this.updatedAt = now;
    }

    /** Says when to work it out, or to work it out again. */
    public void due(Instant at, Instant now) {
        this.dueAt = at;
        this.updatedAt = now;
    }

    /** The week is over: from here on it lies between these two moments, wherever the player goes. */
    public void close(ZoneId zone, Instant startsAt, Instant endsAt) {
        this.timeZone = zone.getId();
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    /** @param found what the week came to, or null when nothing of it counts */
    public void write(Contents found, Instant now) {
        this.contents = found == null ? null : found.toJson();
        this.dueAt = null;
        this.updatedAt = now;
        if (madeAt == null) {
            this.madeAt = now;
        }
    }

    /** Whether the week is over as far as its report goes, and its two moments are set. */
    public boolean isClosed() {
        return startsAt != null;
    }

    public UUID getUserId() {
        return userId;
    }

    /** The Monday. */
    public LocalDate getWeek() {
        return week;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    /** The first moment that is not in it any more. */
    public Instant getEndsAt() {
        return endsAt;
    }

    public Optional<Contents> contents() {
        return Optional.ofNullable(contents).map(Contents::fromJson);
    }

    public Instant getDueAt() {
        return dueAt;
    }
}

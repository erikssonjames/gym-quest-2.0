package com.heroweight.social.report;

import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.social.ReportSubject;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * What one player reported about a post, a comment or another player. The phone names it. A
 * reviewer decides about what was reported, and the report keeps how that went.
 */
@Entity
@Table(name = "social_report")
public class Report extends AssignedIdEntity {

    private UUID reporterId;

    @Enumerated(EnumType.STRING)
    private ReportSubject subjectKind;

    private UUID subjectId;
    private UUID reportedUserId;

    @Enumerated(EnumType.STRING)
    private ReportReason reason;

    private String note;

    @Enumerated(EnumType.STRING)
    private ReportStatus status;

    private Instant createdAt;
    private Instant decidedAt;

    protected Report() {}

    public Report(
            UUID id,
            UUID reporterId,
            ReportSubject subjectKind,
            UUID subjectId,
            UUID reportedUserId,
            ReportReason reason,
            String note,
            Instant now) {
        super(id);
        this.reporterId = reporterId;
        this.subjectKind = subjectKind;
        this.subjectId = subjectId;
        this.reportedUserId = reportedUserId;
        this.reason = reason;
        this.note = note;
        this.status = ReportStatus.OPEN;
        this.createdAt = now;
    }

    /**
     * Takes the report out of the open ones, whichever way it went.
     *
     * @return false when it was not open any more, and nothing changed
     */
    public boolean close(ReportStatus status, Instant now) {
        if (this.status != ReportStatus.OPEN) {
            return false;
        }
        this.status = status;
        this.decidedAt = now;
        return true;
    }

    public UUID getReporterId() {
        return reporterId;
    }

    public ReportSubject getSubjectKind() {
        return subjectKind;
    }

    public UUID getSubjectId() {
        return subjectId;
    }

    public UUID getReportedUserId() {
        return reportedUserId;
    }

    public ReportStatus getStatus() {
        return status;
    }
}

package com.heroweight.integrity.assessment;

import com.heroweight.integrity.Logging;
import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * What the plausibility rules made of one finished workout. Its id is the workout's id. It outlives
 * the workout: a player who deletes a flagged workout does not delete the flag with it.
 */
@Entity
@Table(name = "workout_assessment")
public class WorkoutAssessment extends AssignedIdEntity {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private AssessmentStatus status;

    @Enumerated(EnumType.STRING)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    private Logging logging;

    private Instant occurredAt;
    private int setCount;
    private BigDecimal volumeKg;
    private int rulesVersion;
    private Instant assessedAt;
    private Instant deletedAt;
    private UUID reviewedBy;
    private Instant reviewedAt;
    private String reviewNote;

    @Enumerated(EnumType.STRING)
    private AssessmentStatus revokedFrom;

    private Instant revocationLiftedAt;

    protected WorkoutAssessment() {}

    /**
     * @param severity the worst flag of the workout, or null without flags
     * @param occurredAt when the workout counts as done
     */
    public WorkoutAssessment(
            UUID workoutId,
            UUID userId,
            AssessmentStatus status,
            Severity severity,
            Logging logging,
            Instant occurredAt,
            int setCount,
            BigDecimal volumeKg,
            int rulesVersion,
            Instant now) {
        super(workoutId);
        this.userId = userId;
        this.status = status;
        this.severity = severity;
        this.logging = logging;
        this.occurredAt = occurredAt;
        this.setCount = setCount;
        this.volumeKg = volumeKg;
        this.rulesVersion = rulesVersion;
        this.assessedAt = now;
    }

    /** Stands in for a workout that was deleted before its assessment, so that it is never assessed. */
    public static WorkoutAssessment unseen(UUID workoutId, UUID userId, int rulesVersion, Instant now) {
        WorkoutAssessment assessment = new WorkoutAssessment(
                workoutId, userId, AssessmentStatus.UNSEEN, null, null, null, 0, BigDecimal.ZERO, rulesVersion, now);
        assessment.deletedAt = now;
        return assessment;
    }

    /** The player deleted the workout. */
    public void markDeleted(Instant now) {
        if (deletedAt == null) {
            deletedAt = now;
        }
    }

    /** A reviewer decided about the held XP. */
    public void review(boolean approved, UUID reviewer, String note, Instant now) {
        this.status = approved ? AssessmentStatus.APPROVED : AssessmentStatus.REJECTED;
        this.reviewedBy = reviewer;
        this.reviewedAt = now;
        this.reviewNote = note;
    }

    /**
     * A reviewer took the XP of this workout back. Only a workout that was paid and still stands
     * can be revoked, and only if the sanction was not lifted before it got here. Returns whether
     * it was.
     */
    public boolean revoke() {
        if (deletedAt != null || revocationLiftedAt != null || !AssessmentStatus.COUNTED.contains(status)) {
            return false;
        }
        revokedFrom = status;
        status = AssessmentStatus.REVOKED;
        return true;
    }

    /**
     * The sanction that took the XP back was lifted: the workout is what it was before. From now
     * on it cannot be revoked, also not by the sanction itself arriving late. Returns whether the
     * XP is to be given back, which it is not for a workout the player deleted in the meantime.
     */
    public boolean reinstate(Instant now) {
        boolean revoked = status == AssessmentStatus.REVOKED;
        if (revocationLiftedAt == null) {
            revocationLiftedAt = now;
        }
        if (!revoked) {
            return false;
        }
        status = revokedFrom;
        revokedFrom = null;
        return deletedAt == null;
    }

    /** A sanction took this workout's XP back and was lifted again. */
    public boolean wasReinstated() {
        return revocationLiftedAt != null;
    }

    /** Held, and still there for a reviewer to decide. */

    public boolean isOpenHold() {
        return status == AssessmentStatus.HELD && deletedAt == null;
    }

    public UUID getUserId() {
        return userId;
    }

    public AssessmentStatus getStatus() {
        return status;
    }

    public Severity getSeverity() {
        return severity;
    }

    public Logging getLogging() {
        return logging;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public int getSetCount() {
        return setCount;
    }

    public BigDecimal getVolumeKg() {
        return volumeKg;
    }

    public Instant getAssessedAt() {
        return assessedAt;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }
}

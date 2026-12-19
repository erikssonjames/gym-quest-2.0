package com.heroweight.moderation.sanction;

import com.heroweight.moderation.SanctionKind;
import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Something a reviewer did about a player, above holding XP: who, what, why, and what became of it.
 * It is never deleted. Lifting it and the player's one appeal against it are written into the
 * same row, so the row is the whole story of the sanction.
 */
@Entity
@Table(name = "sanction")
public class Sanction extends AssignedIdEntity {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private SanctionKind kind;

    private UUID workoutId;
    private String reason;
    private UUID imposedBy;
    private Instant imposedAt;
    private UUID liftedBy;
    private Instant liftedAt;
    private String liftNote;
    private String appealText;
    private Instant appealedAt;
    private Boolean appealGranted;
    private String appealAnswer;
    private Instant appealDecidedAt;

    protected Sanction() {}

    /**
     * @param workoutId the workout whose XP is taken back, for an XP reversal; otherwise null
     * @param reason why, in words the player reads
     */
    public Sanction(
            UUID id, UUID userId, SanctionKind kind, UUID workoutId, String reason, UUID imposedBy, Instant now) {
        super(id);
        this.userId = userId;
        this.kind = kind;
        this.workoutId = workoutId;
        this.reason = reason;
        this.imposedBy = imposedBy;
        this.imposedAt = now;
    }

    public void lift(UUID by, String note, Instant now) {
        this.liftedBy = by;
        this.liftedAt = now;
        this.liftNote = note;
    }

    public void appeal(String text, Instant now) {
        this.appealText = text;
        this.appealedAt = now;
    }

    public void decideAppeal(boolean granted, String answer, Instant now) {
        this.appealGranted = granted;
        this.appealAnswer = answer;
        this.appealDecidedAt = now;
    }

    public boolean isLifted() {
        return liftedAt != null;
    }

    public boolean isAppealed() {
        return appealedAt != null;
    }

    /** Appealed, and nobody has answered yet. */
    public boolean hasOpenAppeal() {
        return appealedAt != null && appealDecidedAt == null;
    }

    public UUID getUserId() {
        return userId;
    }

    public SanctionKind getKind() {
        return kind;
    }

    public UUID getWorkoutId() {
        return workoutId;
    }

    public String getReason() {
        return reason;
    }

    public Instant getImposedAt() {
        return imposedAt;
    }

    public Instant getLiftedAt() {
        return liftedAt;
    }

    public String getAppealText() {
        return appealText;
    }

    public Instant getAppealedAt() {
        return appealedAt;
    }

    /** Null while the appeal is open, and when there is none. */
    public Boolean getAppealGranted() {
        return appealGranted;
    }

    public String getAppealAnswer() {
        return appealAnswer;
    }

    public Instant getAppealDecidedAt() {
        return appealDecidedAt;
    }
}

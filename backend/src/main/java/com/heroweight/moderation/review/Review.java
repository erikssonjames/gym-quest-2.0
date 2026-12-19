package com.heroweight.moderation.review;

import com.heroweight.moderation.ReviewKind;
import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * One thing a person has to decide, or has decided: the entry in the queue, and afterwards the
 * record of who decided what. What the thing is, is another module's business; the review only
 * has the sentences that module described it with.
 */
@Entity
@Table(name = "review")
public class Review extends AssignedIdEntity {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<String>> SENTENCES = new TypeReference<>() {};

    @Enumerated(EnumType.STRING)
    private ReviewKind kind;

    private UUID subjectId;
    private UUID userId;
    private Instant occurredAt;
    private String summary;

    /** The notes as a JSON array of sentences. */
    @JdbcTypeCode(SqlTypes.JSON)
    private String notes;

    private UUID videoId;

    @Enumerated(EnumType.STRING)
    private ReviewStatus status;

    private Instant openedAt;
    private UUID decidedBy;
    private Instant decidedAt;
    private String decisionNote;

    protected Review() {}

    public Review(
            UUID id,
            ReviewKind kind,
            UUID subjectId,
            UUID userId,
            Instant occurredAt,
            String summary,
            List<String> notes,
            UUID videoId,
            Instant now) {
        super(id);
        this.kind = kind;
        this.subjectId = subjectId;
        this.userId = userId;
        this.occurredAt = occurredAt;
        this.summary = summary;
        this.notes = JSON.writeValueAsString(notes);
        this.videoId = videoId;
        this.status = ReviewStatus.OPEN;
        this.openedAt = now;
    }

    /**
     * Stands in for a review that was withdrawn before it was asked for, so that the request still
     * on its way opens nothing.
     */
    public static Review withdrawnUnseen(UUID id, ReviewKind kind, UUID subjectId, UUID userId, Instant now) {
        Review review = new Review(id, kind, subjectId, userId, null, "", List.of(), null, now);
        review.status = ReviewStatus.WITHDRAWN;
        return review;
    }

    public void decide(boolean approved, UUID reviewer, String note, Instant now) {
        this.status = approved ? ReviewStatus.APPROVED : ReviewStatus.REJECTED;
        this.decidedBy = reviewer;
        this.decidedAt = now;
        this.decisionNote = note;
    }

    public void withdraw() {
        this.status = ReviewStatus.WITHDRAWN;
    }

    public boolean isOpen() {
        return status == ReviewStatus.OPEN;
    }

    public ReviewKind getKind() {
        return kind;
    }

    public UUID getSubjectId() {
        return subjectId;
    }

    public UUID getUserId() {
        return userId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getSummary() {
        return summary;
    }

    public List<String> getNotes() {
        return JSON.readValue(notes, SENTENCES);
    }

    public UUID getVideoId() {
        return videoId;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public Instant getOpenedAt() {
        return openedAt;
    }

    /** Who decided it. Null while it is open, and for one that was withdrawn. */
    public UUID getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    /** What the reviewer wrote down with the decision, or null. */
    public String getDecisionNote() {
        return decisionNote;
    }
}

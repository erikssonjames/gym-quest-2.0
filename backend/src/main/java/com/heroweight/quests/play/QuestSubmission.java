package com.heroweight.quests.play;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A video a player handed in to prove a skill quest. The phone names it. It is the subject of a
 * review in moderation's queue, and keeps what the reviewer decided and wrote.
 */
@Entity
@Table(name = "quest_submission")
public class QuestSubmission extends AssignedIdEntity {

    private UUID userId;
    private String questId;
    private UUID videoId;

    @Enumerated(EnumType.STRING)
    private SubmissionStatus status;

    private String note;
    private Instant createdAt;
    private Instant decidedAt;

    protected QuestSubmission() {}

    public QuestSubmission(UUID id, UUID userId, String questId, UUID videoId, Instant now) {
        super(id);
        this.userId = userId;
        this.questId = questId;
        this.videoId = videoId;
        this.status = SubmissionStatus.PENDING;
        this.createdAt = now;
    }

    /** @param note what the reviewer wrote down, or null */
    public void decide(boolean approved, String note, Instant now) {
        this.status = approved ? SubmissionStatus.APPROVED : SubmissionStatus.REJECTED;
        this.note = note;
        this.decidedAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getQuestId() {
        return questId;
    }

    public UUID getVideoId() {
        return videoId;
    }

    public SubmissionStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

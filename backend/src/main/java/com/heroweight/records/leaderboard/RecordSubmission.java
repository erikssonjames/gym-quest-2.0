package com.heroweight.records.leaderboard;

import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.records.personal.Mark;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A video a player handed in to put one set on a leaderboard. The phone names it. It is the
 * subject of a review in moderation's queue, and keeps what the reviewer decided and wrote. What
 * the set was is copied from the workout when the video is handed in. Accepted, it is the player's
 * entry on the board for as long as the workout counts.
 */
@Entity
@Table(name = "record_submission")
public class RecordSubmission extends AssignedIdEntity {

    private UUID userId;
    private String boardId;
    private UUID workoutId;
    private UUID videoId;
    private String exerciseName;
    private BigDecimal value;
    private Integer reps;
    private BigDecimal weightKg;
    private Integer seconds;
    private Instant achievedAt;

    @Enumerated(EnumType.STRING)
    private RecordSubmissionStatus status;

    private String note;
    private Instant createdAt;
    private Instant decidedAt;

    protected RecordSubmission() {}

    /**
     * @param mark the set, as the workout has it
     * @param achievedAt when the workout counted as done
     */
    public RecordSubmission(
            UUID id, UUID userId, String boardId, UUID workoutId, UUID videoId, Mark mark, Instant achievedAt, Instant now) {
        super(id);
        this.userId = userId;
        this.boardId = boardId;
        this.workoutId = workoutId;
        this.videoId = videoId;
        this.exerciseName = mark.exerciseName();
        this.value = mark.value();
        this.reps = mark.reps();
        this.weightKg = mark.weightKg();
        this.seconds = mark.seconds();
        this.achievedAt = achievedAt;
        this.status = RecordSubmissionStatus.PENDING;
        this.createdAt = now;
    }

    /** @param note what the reviewer wrote down, or null */
    public void decide(boolean approved, String note, Instant now) {
        this.status = approved ? RecordSubmissionStatus.APPROVED : RecordSubmissionStatus.REJECTED;
        this.note = note;
        this.decidedAt = now;
    }

    /** Its workout stopped counting before anyone decided. */
    public void withdraw(Instant now) {
        this.status = RecordSubmissionStatus.WITHDRAWN;
        this.decidedAt = now;
    }

    /** Whether this entry ranks above the other on their board: more of it, or as much but earlier. */
    public boolean ranksAbove(RecordSubmission other) {
        int byValue = value.compareTo(other.value);
        if (byValue != 0) {
            return byValue > 0;
        }
        int byTime = achievedAt.compareTo(other.achievedAt);
        return byTime != 0 ? byTime < 0 : getId().compareTo(other.getId()) < 0;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getBoardId() {
        return boardId;
    }

    public UUID getWorkoutId() {
        return workoutId;
    }

    public UUID getVideoId() {
        return videoId;
    }

    public String getExerciseName() {
        return exerciseName;
    }

    /** What the board ranks it by: kilograms, reps or seconds. */
    public BigDecimal getValue() {
        return value;
    }

    public Integer getReps() {
        return reps;
    }

    public BigDecimal getWeightKg() {
        return weightKg;
    }

    public Integer getSeconds() {
        return seconds;
    }

    public Instant getAchievedAt() {
        return achievedAt;
    }

    public RecordSubmissionStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

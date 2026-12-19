package com.heroweight.media.video;

import com.heroweight.moderation.ReviewKind;
import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A video a player uploaded, and where it stands. The file itself is in the object store; this row
 * says whose it is, how far the upload and the check got, and what it is evidence for, if anything.
 * {@code deleteAfter} is the one rule about how long it is kept: when that moment has passed, row
 * and file are removed.
 */
@Entity
@Table(name = "video")
public class Video extends AssignedIdEntity {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private VideoStatus status;

    @Enumerated(EnumType.STRING)
    private VideoSource source;

    private String contentType;
    private long sizeBytes;
    private long partSize;
    private String uploadId;
    private Integer durationMs;
    private Integer width;
    private Integer height;
    private Instant recordedAt;
    private boolean hasPoster;

    @Enumerated(EnumType.STRING)
    private VideoFailure failure;

    private int checkAttempts;
    private Instant checkStartedAt;

    @Enumerated(EnumType.STRING)
    private ReviewKind reviewKind;

    private UUID reviewSubjectId;
    private Instant createdAt;
    private Instant uploadedAt;
    private Instant checkedAt;
    private Instant decidedAt;
    private Instant deleteAfter;

    protected Video() {}

    /**
     * @param partSize the size of every part of the upload but the last
     * @param uploadId the store's id for the upload in parts
     * @param deleteAfter when the upload counts as given up
     */
    public Video(
            UUID id,
            UUID userId,
            VideoSource source,
            String contentType,
            long sizeBytes,
            long partSize,
            String uploadId,
            Instant now,
            Instant deleteAfter) {
        super(id);
        this.userId = userId;
        this.status = VideoStatus.UPLOADING;
        this.source = source;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.partSize = partSize;
        this.uploadId = uploadId;
        this.createdAt = now;
        this.deleteAfter = deleteAfter;
    }

    /** Where the file is in the store. */
    public String key() {
        return "videos/" + userId + "/" + getId();
    }

    /** Where its poster is: one frame as a picture, made by the check. */
    public String posterKey() {
        return key() + ".poster.jpg";
    }

    /** Everything this video has in the store. */
    public List<String> keys() {
        return List.of(key(), posterKey());
    }

    /** How many parts the upload has. */
    public int partCount() {
        return (int) ((sizeBytes + partSize - 1) / partSize);
    }

    /** How big part {@code number} has to be: all the same but the last, which is what is left. */
    public long sizeOfPart(int number) {
        return number < partCount() ? partSize : sizeBytes - partSize * (partCount() - 1);
    }

    /** Every part arrived and the store joined them. The check decides how long it is kept. */
    public void uploaded(Instant now) {
        this.status = VideoStatus.UPLOADED;
        this.uploadId = null;
        this.uploadedAt = now;
        this.deleteAfter = null;
    }

    public void startCheck(Instant now) {
        this.status = VideoStatus.CHECKING;
        this.checkAttempts++;
        this.checkStartedAt = now;
    }

    /** A check that did not finish. The video waits for the next one. */
    public void checkLater() {
        this.status = VideoStatus.UPLOADED;
    }

    /**
     * @param recordedAt when the file says it was recorded, or null if it does not say
     * @param deleteAfter until when it is kept if nothing is made of it
     */
    public void ready(
            int durationMs, int width, int height, Instant recordedAt, boolean hasPoster, Instant now, Instant deleteAfter) {
        this.status = VideoStatus.READY;
        this.durationMs = durationMs;
        this.width = width;
        this.height = height;
        this.recordedAt = recordedAt;
        this.hasPoster = hasPoster;
        this.checkedAt = now;
        this.deleteAfter = deleteAfter;
    }

    public void failed(VideoFailure failure, Instant now, Instant deleteAfter) {
        this.status = VideoStatus.FAILED;
        this.failure = failure;
        this.checkedAt = now;
        this.deleteAfter = deleteAfter;
    }

    /** The video was handed in as evidence for something a reviewer will decide. It is kept until then. */
    public void handIn(ReviewKind kind, UUID subjectId) {
        this.reviewKind = kind;
        this.reviewSubjectId = subjectId;
        this.deleteAfter = null;
    }

    /** What it was handed in for went away undecided. */
    public void takeBack(Instant deleteAfter) {
        this.reviewKind = null;
        this.reviewSubjectId = null;
        this.deleteAfter = deleteAfter;
    }

    /** @param deleteAfter until when a rejected video is kept; null for an approved one, which stays */
    public void decide(boolean approved, Instant now, Instant deleteAfter) {
        this.status = approved ? VideoStatus.APPROVED : VideoStatus.REJECTED;
        this.decidedAt = now;
        this.deleteAfter = deleteAfter;
    }

    /** Handed in for a review that is not decided yet. */
    public boolean isUnderReview() {
        return reviewSubjectId != null && status == VideoStatus.READY;
    }

    public UUID getUserId() {
        return userId;
    }

    public VideoStatus getStatus() {
        return status;
    }

    public VideoSource getSource() {
        return source;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public long getPartSize() {
        return partSize;
    }

    public String getUploadId() {
        return uploadId;
    }

    public Integer getDurationMs() {
        return durationMs;
    }

    public Integer getWidth() {
        return width;
    }

    public Integer getHeight() {
        return height;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public boolean hasPoster() {
        return hasPoster;
    }

    public VideoFailure getFailure() {
        return failure;
    }

    public int getCheckAttempts() {
        return checkAttempts;
    }

    public Instant getCheckStartedAt() {
        return checkStartedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

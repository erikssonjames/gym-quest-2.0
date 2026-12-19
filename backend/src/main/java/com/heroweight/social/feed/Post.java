package com.heroweight.social.feed;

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
 * A post on the feed: something a player did that the people who follow them get to see. What it
 * says was written when it was made, because the thing it is about belongs to another module. The
 * backend names a post (UUIDv7), so a newer post has a higher id.
 *
 * <p>A post is never changed. It leaves the feed when its owner or a reviewer takes it off, and is
 * not shown while the thing it rests on is {@link Withheld}.
 */
@Entity
@Table(name = "feed_post")
public class Post extends AssignedIdEntity {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<String>> SENTENCES = new TypeReference<>() {};

    /** What a post can say besides its headline, depending on its kind. */
    public record Details(
            List<String> lines, Integer level, String rankId, Long xp, String boardId, SharedWorkout workout) {

        public static Details none() {
            return new Details(List.of(), null, null, null, null, null);
        }

        public static Details lines(List<String> lines) {
            return new Details(lines, null, null, null, null, null);
        }
    }

    /** One exercise of a shared workout, under the name it had then. */
    public record SharedExercise(String name, int sets) {}

    /**
     * A shared workout in numbers. The lines say the same in sentences, for whoever reads those: a
     * reviewer, and an app from before this.
     *
     * @param volumeKg null when nothing was lifted
     * @param exercises the first ones, as many as the lines name
     * @param moreExercises how many are not among them
     */
    public record SharedWorkout(
            int minutes, int sets, Long volumeKg, List<SharedExercise> exercises, int moreExercises) {}

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private PostKind kind;

    private UUID subjectId;
    private UUID workoutId;
    private Instant occurredAt;
    private String headline;

    /** The lines as a JSON array of sentences. */
    @JdbcTypeCode(SqlTypes.JSON)
    private String lines;

    /** A {@link SharedWorkout} as JSON, or null. */
    @JdbcTypeCode(SqlTypes.JSON)
    private String workout;

    private Integer level;
    private String rankId;
    private Long xp;
    private String boardId;
    private Instant removedAt;

    @Enumerated(EnumType.STRING)
    private RemovedBy removedBy;

    private Instant createdAt;

    protected Post() {}

    /**
     * @param subjectId what the post is about; there is one post per kind and subject
     * @param workoutId the workout it rests on, or null
     */
    public Post(
            UUID id,
            UUID userId,
            PostKind kind,
            UUID subjectId,
            UUID workoutId,
            Instant occurredAt,
            String headline,
            Details details,
            Instant now) {
        super(id);
        this.userId = userId;
        this.kind = kind;
        this.subjectId = subjectId;
        this.workoutId = workoutId;
        this.occurredAt = occurredAt;
        this.headline = headline;
        this.lines = JSON.writeValueAsString(details.lines());
        this.workout = details.workout() == null ? null : JSON.writeValueAsString(details.workout());
        this.level = details.level();
        this.rankId = details.rankId();
        this.xp = details.xp();
        this.boardId = details.boardId();
        this.createdAt = now;
    }

    /** Takes the post off the feed. A post a reviewer took off stays off, whoever asks next. */
    public void remove(RemovedBy by, Instant now) {
        if (removedBy == RemovedBy.REVIEWER) {
            return;
        }
        this.removedAt = now;
        this.removedBy = by;
    }

    /** Puts a post back that its owner took off. Returns false for one a reviewer took off. */
    public boolean restore() {
        if (removedBy == RemovedBy.REVIEWER) {
            return false;
        }
        this.removedAt = null;
        this.removedBy = null;
        return true;
    }

    public boolean isRemoved() {
        return removedAt != null;
    }

    public RemovedBy getRemovedBy() {
        return removedBy;
    }

    public UUID getUserId() {
        return userId;
    }

    public PostKind getKind() {
        return kind;
    }

    public UUID getSubjectId() {
        return subjectId;
    }

    public UUID getWorkoutId() {
        return workoutId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getHeadline() {
        return headline;
    }

    public List<String> getLines() {
        return JSON.readValue(lines, SENTENCES);
    }

    /** What a shared workout was, or null for another kind of post and for one from before this was kept. */
    public SharedWorkout getWorkout() {
        return workout == null ? null : JSON.readValue(workout, SharedWorkout.class);
    }

    public Integer getLevel() {
        return level;
    }

    public String getRankId() {
        return rankId;
    }

    public Long getXp() {
        return xp;
    }

    public String getBoardId() {
        return boardId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

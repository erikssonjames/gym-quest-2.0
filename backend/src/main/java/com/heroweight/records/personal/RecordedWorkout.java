package com.heroweight.records.personal;

import com.heroweight.integrity.Logging;
import com.heroweight.platform.AssignedIdEntity;
import com.heroweight.records.Measure;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * What records know of one workout: whose it is, the best set of each of its exercises, and
 * whether it counts. Its id is the workout's id.
 *
 * <p>Two modules tell of a workout, in either order. Training tells of the sets, with the weights
 * that integrity leaves out of what it passes on. Integrity says whether the workout counts. The
 * row is made by whichever is heard first and counts once both were.
 */
@Entity
@Table(name = "record_workout")
public class RecordedWorkout extends AssignedIdEntity {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Mark>> MARKS = new TypeReference<>() {};

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private RecordedStatus status;

    @Enumerated(EnumType.STRING)
    private Logging logging;

    private Instant occurredAt;

    /** The marks as a JSON array, or null while training has not told of the sets. */
    @JdbcTypeCode(SqlTypes.JSON)
    private String marks;

    private Instant createdAt;
    private Instant updatedAt;

    protected RecordedWorkout() {}

    private RecordedWorkout(UUID workoutId, UUID userId, RecordedStatus status, Instant now) {
        super(workoutId);
        this.userId = userId;
        this.status = status;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** A workout training told of before integrity did. */
    public static RecordedWorkout finished(UUID workoutId, UUID userId, Instant occurredAt, List<Mark> marks, Instant now) {
        RecordedWorkout workout = new RecordedWorkout(workoutId, userId, RecordedStatus.UNASSESSED, now);
        workout.occurredAt = occurredAt;
        workout.marks = JSON.writeValueAsString(marks);
        return workout;
    }

    /** A workout integrity told of before training did. */
    public static RecordedWorkout assessed(
            UUID workoutId, UUID userId, boolean held, Logging logging, Instant occurredAt, Instant now) {
        RecordedWorkout workout =
                new RecordedWorkout(workoutId, userId, held ? RecordedStatus.HELD : RecordedStatus.STANDING, now);
        workout.logging = logging;
        workout.occurredAt = occurredAt;
        return workout;
    }

    /**
     * Stands in for a workout that was deleted before records heard of it, so that what is still
     * on its way counts nothing.
     */
    public static RecordedWorkout deletedUnseen(UUID workoutId, UUID userId, Instant now) {
        return new RecordedWorkout(workoutId, userId, RecordedStatus.DELETED, now);
    }

    /** Whether the workout counts towards records right now. */
    public boolean counts() {
        return status.counts() && logging != Logging.TOO_LATE && marks != null;
    }

    /** Its marks. Only for a workout whose sets were told of. */
    public List<Mark> marks() {
        return JSON.readValue(marks, MARKS);
    }

    /** Its best set of this exercise by this measure, if it has one. */
    public Optional<Mark> mark(UUID exerciseId, Measure measure) {
        return marks == null
                ? Optional.empty()
                : marks().stream()
                        .filter(mark -> mark.exerciseId().equals(exerciseId) && mark.measure() == measure)
                        .findFirst();
    }

    /** Training told of the sets. Returns whether the workout counts from now on. */
    public boolean heardSets(List<Mark> found, Instant now) {
        if (marks != null || status == RecordedStatus.DELETED) {
            return false;
        }
        this.marks = JSON.writeValueAsString(found);
        this.updatedAt = now;
        return counts();
    }

    /**
     * Integrity assessed it. Returns whether the workout counts from now on.
     *
     * @param occurredAt when the workout counts as done, which is integrity's to say
     */
    public boolean heardAssessment(boolean held, Logging logging, Instant occurredAt, Instant now) {
        if (status != RecordedStatus.UNASSESSED) {
            return false;
        }
        this.logging = logging;
        this.occurredAt = occurredAt;
        become(held ? RecordedStatus.HELD : RecordedStatus.STANDING, now);
        return counts();
    }

    /** A reviewer decided about its held XP. Returns whether it counts from now on. */
    public boolean review(boolean approved, Instant now) {
        if (status != RecordedStatus.HELD) {
            return false;
        }
        become(approved ? RecordedStatus.STANDING : RecordedStatus.REJECTED, now);
        return counts();
    }

    /** A reviewer took its XP back. Returns whether it counted until now. */
    public boolean revoke(Instant now) {
        if (status != RecordedStatus.STANDING) {
            // Not let through, gone, or reinstated already: the lifting overtook the sanction.
            return false;
        }
        boolean counted = counts();
        become(RecordedStatus.REVOKED, now);
        return counted;
    }

    /** The sanction was lifted. Returns whether it counts again from now on. */
    public boolean reinstate(Instant now) {
        if (status == RecordedStatus.STANDING) {
            // The lifting overtook the sanction it lifts. Noted, so that the sanction does nothing.
            become(RecordedStatus.REINSTATED, now);
            return false;
        }
        if (status != RecordedStatus.REVOKED) {
            return false;
        }
        become(RecordedStatus.REINSTATED, now);
        return counts();
    }

    /** Its player deleted it. Returns whether it counted until now. */
    public boolean delete(Instant now) {
        if (status == RecordedStatus.DELETED) {
            return false;
        }
        boolean counted = counts();
        become(RecordedStatus.DELETED, now);
        return counted;
    }

    private void become(RecordedStatus next, Instant now) {
        this.status = next;
        this.updatedAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public RecordedStatus getStatus() {
        return status;
    }

    /** When the workout counts as done. */
    public Instant getOccurredAt() {
        return occurredAt;
    }
}

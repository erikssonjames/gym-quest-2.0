package com.heroweight.quests.play;

import com.heroweight.integrity.Logging;
import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * What quests know of one workout: whose it is, which of the player's days it belongs to, its sets
 * added up per exercise, and whether it counts. Its id is the workout's id. Quest progress is not
 * stored anywhere; it is counted from the rows that count, so a workout that stops counting takes
 * its progress with it.
 */
@Entity
@Table(name = "quest_activity")
public class Activity extends AssignedIdEntity {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Done.Part>> PARTS = new TypeReference<>() {};

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private ActivityStatus status;

    @Enumerated(EnumType.STRING)
    private Logging logging;

    private Instant occurredAt;
    private LocalDate day;

    /** The parts as a JSON array. */
    @JdbcTypeCode(SqlTypes.JSON)
    private String parts;

    private Instant createdAt;
    private Instant updatedAt;

    protected Activity() {}

    /**
     * @param occurredAt when the workout counts as done
     * @param day the player's own day that moment falls on
     */
    public Activity(
            UUID workoutId,
            UUID userId,
            ActivityStatus status,
            Logging logging,
            Instant occurredAt,
            LocalDate day,
            List<Done.Part> parts,
            Instant now) {
        super(workoutId);
        this.userId = userId;
        this.status = status;
        this.logging = logging;
        this.occurredAt = occurredAt;
        this.day = day;
        this.parts = JSON.writeValueAsString(parts);
        this.createdAt = now;
        this.updatedAt = now;
    }

    /**
     * Stands in for a workout that was deleted before quests heard of it, so that the assessment
     * still on its way counts nothing.
     */
    public static Activity deletedUnseen(UUID workoutId, UUID userId, Instant now) {
        return new Activity(workoutId, userId, ActivityStatus.DELETED, null, null, null, List.of(), now);
    }

    /** Whether the workout counts towards quests and badges right now. */
    public boolean counts() {
        return status.counts() && logging != Logging.TOO_LATE;
    }

    /** The workout as counting sees it. Only for one that was heard of with its sets. */
    public Done done() {
        return new Done(day, JSON.readValue(parts, PARTS));
    }

    /** A reviewer decided about its held XP. Returns whether it counts from now on. */
    public boolean review(boolean approved, Instant now) {
        if (status != ActivityStatus.HELD) {
            return false;
        }
        become(approved ? ActivityStatus.STANDING : ActivityStatus.REJECTED, now);
        return counts();
    }

    /** A reviewer took its XP back. Returns whether it counted until now. */
    public boolean revoke(Instant now) {
        if (status != ActivityStatus.STANDING) {
            // Not paid, gone, or reinstated already: the lifting overtook the sanction.
            return false;
        }
        boolean counted = counts();
        become(ActivityStatus.REVOKED, now);
        return counted;
    }

    /** The sanction was lifted. Returns whether it counts again from now on. */
    public boolean reinstate(Instant now) {
        if (status == ActivityStatus.STANDING) {
            // The lifting overtook the sanction it lifts. Noted, so that the sanction does nothing.
            become(ActivityStatus.REINSTATED, now);
            return false;
        }
        if (status != ActivityStatus.REVOKED) {
            return false;
        }
        become(ActivityStatus.REINSTATED, now);
        return counts();
    }

    /** Its player deleted it. Returns whether it counted until now. */
    public boolean delete(Instant now) {
        if (status == ActivityStatus.DELETED) {
            return false;
        }
        boolean counted = counts();
        become(ActivityStatus.DELETED, now);
        return counted;
    }

    private void become(ActivityStatus next, Instant now) {
        this.status = next;
        this.updatedAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public ActivityStatus getStatus() {
        return status;
    }

    public LocalDate getDay() {
        return day;
    }
}

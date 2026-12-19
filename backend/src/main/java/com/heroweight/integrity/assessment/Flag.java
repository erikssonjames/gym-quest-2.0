package com.heroweight.integrity.assessment;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * What one plausibility rule noted about a workout. The message is a sentence the player and a
 * reviewer can both read. A flag is written once and never changed.
 */
@Entity
@Table(name = "integrity_flag")
public class Flag extends AssignedIdEntity {

    private UUID workoutId;
    private UUID userId;

    @Enumerated(EnumType.STRING)
    private FlagRule rule;

    @Enumerated(EnumType.STRING)
    private Severity severity;

    private String message;
    private Instant createdAt;

    protected Flag() {}

    public Flag(UUID id, UUID workoutId, UUID userId, FlagRule rule, Severity severity, String message, Instant now) {
        super(id);
        this.workoutId = workoutId;
        this.userId = userId;
        this.rule = rule;
        this.severity = severity;
        this.message = message;
        this.createdAt = now;
    }

    public UUID getWorkoutId() {
        return workoutId;
    }

    public FlagRule getRule() {
        return rule;
    }

    public Severity getSeverity() {
        return severity;
    }

    public String getMessage() {
        return message;
    }
}

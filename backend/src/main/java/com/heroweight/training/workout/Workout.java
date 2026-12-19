package com.heroweight.training.workout;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A workout that was done or is being done. Its id and its times come from the phone. Once it is
 * finished it no longer changes. Its sets are {@link WorkoutSet} rows that refer to it by id.
 */
@Entity
@Table(name = "workout")
public class Workout extends AssignedIdEntity {

    private UUID userId;
    private UUID planId;
    private String name;
    private Instant startedAt;
    private Instant finishedAt;
    private int setCount;
    private BigDecimal volumeKg;
    private Instant createdAt;
    private Instant updatedAt;

    protected Workout() {}

    public Workout(UUID id, UUID userId, Instant now) {
        super(id);
        this.userId = userId;
        this.volumeKg = BigDecimal.ZERO;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Takes over what the phone says about the workout, and the totals of its sets. */
    public void update(
            UUID planId,
            String name,
            Instant startedAt,
            Instant finishedAt,
            int setCount,
            BigDecimal volumeKg,
            Instant now) {
        this.planId = planId;
        this.name = name;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.setCount = setCount;
        this.volumeKg = volumeKg;
        this.updatedAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getPlanId() {
        return planId;
    }

    public String getName() {
        return name;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public boolean isFinished() {
        return finishedAt != null;
    }

    public int getSetCount() {
        return setCount;
    }

    public BigDecimal getVolumeKg() {
        return volumeKg;
    }
}

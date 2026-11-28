package com.gymquest.integrity.assessment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WorkoutAssessmentRepository extends JpaRepository<WorkoutAssessment, UUID> {

    /** The player's biggest workout since {@code since}, and how many there were. */
    record VolumeHistory(BigDecimal biggestKg, Long workouts) {}

    /** How many of a player's assessments ended in this status with this worst flag. */
    record Tally(AssessmentStatus status, Severity severity, Long workouts) {}

    @Query("""
            select new com.gymquest.integrity.assessment.WorkoutAssessmentRepository$VolumeHistory(
                max(a.volumeKg), count(a))
            from WorkoutAssessment a
            where a.userId = :userId and a.deletedAt is null and a.occurredAt >= :since and a.status in :counted
            """)
    VolumeHistory volumeHistory(UUID userId, Instant since, Collection<AssessmentStatus> counted);

    /** Everything the trust score is made of. Deleted workouts are part of it. */
    @Query("""
            select new com.gymquest.integrity.assessment.WorkoutAssessmentRepository$Tally(
                a.status, a.severity, count(a))
            from WorkoutAssessment a
            where a.userId = :userId
            group by a.status, a.severity
            """)
    List<Tally> tally(UUID userId);

    /** Workouts whose XP waits for a reviewer, the one that has waited longest first. */
    @Query("""
            select a from WorkoutAssessment a
            where a.status = com.gymquest.integrity.assessment.AssessmentStatus.HELD and a.deletedAt is null
            order by a.assessedAt, a.id
            """)
    List<WorkoutAssessment> findOpenHolds(Limit limit);

    @Query("select a.userId from WorkoutAssessment a where a.id = :workoutId")
    Optional<UUID> findUserIdOf(UUID workoutId);

    @Modifying
    @Query("delete from WorkoutAssessment a where a.userId = :userId")
    void deleteByUserId(UUID userId);
}

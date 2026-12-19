package com.heroweight.integrity.assessment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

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
            select new com.heroweight.integrity.assessment.WorkoutAssessmentRepository$VolumeHistory(
                max(a.volumeKg), count(a))
            from WorkoutAssessment a
            where a.userId = :userId and a.deletedAt is null and a.occurredAt >= :since and a.status in :counted
            """)
    VolumeHistory volumeHistory(UUID userId, Instant since, Collection<AssessmentStatus> counted);

    /** Everything the trust score is made of. Deleted workouts are part of it. */
    @Query("""
            select new com.heroweight.integrity.assessment.WorkoutAssessmentRepository$Tally(
                a.status, a.severity, count(a))
            from WorkoutAssessment a
            where a.userId = :userId
            group by a.status, a.severity
            """)
    List<Tally> tally(UUID userId);

    /** A player's assessed workouts that still stand, the latest first. */
    @Query("""
            select a from WorkoutAssessment a
            where a.userId = :userId and a.deletedAt is null
              and a.status <> com.heroweight.integrity.assessment.AssessmentStatus.UNSEEN
            order by a.occurredAt desc, a.id desc
            """)
    List<WorkoutAssessment> findLatestOf(UUID userId, Limit limit);

    @Modifying
    @Query("delete from WorkoutAssessment a where a.userId = :userId")
    void deleteByUserId(UUID userId);
}

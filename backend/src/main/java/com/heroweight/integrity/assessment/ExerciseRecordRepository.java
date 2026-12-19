package com.heroweight.integrity.assessment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ExerciseRecordRepository extends JpaRepository<ExerciseRecord, UUID> {

    /** The best a player did of one exercise since some day, and in how many workouts they did it. */
    record Best(UUID exerciseId, BigDecimal bestLoad, Long workouts) {}

    /**
     * The player's bests in these exercises since {@code since}, over the workouts that count as
     * their history. An exercise they have not done in that time is left out.
     */
    @Query("""
            select new com.heroweight.integrity.assessment.ExerciseRecordRepository$Best(
                r.exerciseId, max(r.bestLoad), count(r))
            from ExerciseRecord r, WorkoutAssessment a
            where a.id = r.workoutId and r.userId = :userId and r.exerciseId in :exerciseIds
              and r.occurredAt >= :since and a.status in :counted
            group by r.exerciseId
            """)
    List<Best> bests(UUID userId, Collection<UUID> exerciseIds, Instant since, Collection<AssessmentStatus> counted);

    @Modifying
    @Query("delete from ExerciseRecord r where r.workoutId = :workoutId")
    void deleteByWorkoutId(UUID workoutId);

    @Modifying
    @Query("delete from ExerciseRecord r where r.userId = :userId")
    void deleteByUserId(UUID userId);
}

package com.heroweight.training.workout;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface WorkoutRepository extends JpaRepository<Workout, UUID> {

    /** A user's finished workouts, the one that ended last first. */
    @Query("""
            select w from Workout w
            where w.userId = :userId and w.finishedAt is not null
            order by w.finishedAt desc, w.id desc
            """)
    List<Workout> findHistory(UUID userId, Limit limit);

    /** The same list, continued after the workout that ended at {@code finishedAt} with id {@code id}. */
    @Query("""
            select w from Workout w
            where w.userId = :userId and w.finishedAt is not null
              and (w.finishedAt < :finishedAt or (w.finishedAt = :finishedAt and w.id < :id))
            order by w.finishedAt desc, w.id desc
            """)
    List<Workout> findHistoryAfter(UUID userId, Instant finishedAt, UUID id, Limit limit);

    List<Workout> findByUserId(UUID userId);

    List<Workout> findByFinishedAtIsNullAndUpdatedAtBefore(Instant cutoff);
}

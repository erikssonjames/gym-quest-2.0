package com.heroweight.records.personal;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RecordedWorkoutRepository extends JpaRepository<RecordedWorkout, UUID> {

    /** Every workout of a player that has a time, the earliest first. */
    List<RecordedWorkout> findByUserIdAndOccurredAtIsNotNullOrderByOccurredAtAscIdAsc(UUID userId);

    @Modifying
    @Query("delete from RecordedWorkout w where w.userId = :userId")
    void deleteByUserId(UUID userId);
}

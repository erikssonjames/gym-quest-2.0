package com.heroweight.integrity.assessment;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FlagRepository extends JpaRepository<Flag, UUID> {

    /** The flags of these workouts, each workout's in the order they were raised. */
    List<Flag> findByWorkoutIdInOrderByCreatedAtAscIdAsc(Collection<UUID> workoutIds);

    @Modifying
    @Query("delete from Flag f where f.userId = :userId")
    void deleteByUserId(UUID userId);
}

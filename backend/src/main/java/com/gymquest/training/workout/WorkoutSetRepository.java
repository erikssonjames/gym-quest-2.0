package com.gymquest.training.workout;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WorkoutSetRepository extends JpaRepository<WorkoutSet, UUID> {

    List<WorkoutSet> findByWorkoutIdOrderByPosition(UUID workoutId);

    @Modifying
    @Query("delete from WorkoutSet s where s.workoutId in :workoutIds")
    void deleteByWorkoutIdIn(Collection<UUID> workoutIds);
}

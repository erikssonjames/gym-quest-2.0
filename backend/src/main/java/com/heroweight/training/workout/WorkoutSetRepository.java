package com.heroweight.training.workout;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WorkoutSetRepository extends JpaRepository<WorkoutSet, UUID> {

    List<WorkoutSet> findByWorkoutIdOrderByPosition(UUID workoutId);

    /**
     * The sets of every exercise the user has done, each from the finished workout that had it last.
     * Those of one exercise follow each other, in the order they were done.
     */
    @Query(nativeQuery = true, value = """
            select s.* from workout_set s
            join (
                select distinct on (done.exercise_id) done.exercise_id, w.id as workout_id
                from workout w join workout_set done on done.workout_id = w.id
                where w.user_id = :userId and w.finished_at is not null
                order by done.exercise_id, w.finished_at desc, w.id desc
            ) latest on latest.workout_id = s.workout_id and latest.exercise_id = s.exercise_id
            order by s.exercise_id, s.position
            """)
    List<WorkoutSet> findLastOfEveryExercise(UUID userId);

    /** The sets of this exercise in the finished workouts of the user, those of one workout in order. */
    @Query("""
            select s from WorkoutSet s join Workout w on w.id = s.workoutId
            where w.userId = :userId and w.finishedAt is not null and s.exerciseId = :exerciseId
            order by s.position
            """)
    List<WorkoutSet> findOfExercise(UUID userId, UUID exerciseId);

    /** The sets of those of these workouts that are the user's and finished, those of one in order. */
    @Query("""
            select s from WorkoutSet s join Workout w on w.id = s.workoutId
            where w.userId = :userId and w.finishedAt is not null and w.id in :workoutIds
            order by s.position
            """)
    List<WorkoutSet> findInWorkouts(UUID userId, Collection<UUID> workoutIds);

    /** How many sets of one exercise were done. */
    interface Count {
        UUID getExerciseId();

        int getSets();
    }

    /** The sets of every exercise in the workouts the user finished since then, the most first. */
    @Query(nativeQuery = true, value = """
            select s.exercise_id as "exerciseId", count(*) as "sets"
            from workout_set s
            join workout w on w.id = s.workout_id
            where w.user_id = :userId and w.finished_at >= :since
            group by s.exercise_id
            order by count(*) desc, s.exercise_id
            """)
    List<Count> countByExerciseSince(UUID userId, Instant since);

    @Modifying
    @Query("delete from WorkoutSet s where s.workoutId in :workoutIds")
    void deleteByWorkoutIdIn(Collection<UUID> workoutIds);
}

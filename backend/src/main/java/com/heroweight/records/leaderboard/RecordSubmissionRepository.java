package com.heroweight.records.leaderboard;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RecordSubmissionRepository extends JpaRepository<RecordSubmission, UUID> {

    /**
     * The accepted submissions of a board whose workout counts: everything that stands on it. A
     * player can have several; the best of them is their entry.
     */
    @Query("""
            select s from RecordSubmission s, RecordedWorkout w
            where w.id = s.workoutId and s.boardId = :boardId
              and s.status = com.heroweight.records.leaderboard.RecordSubmissionStatus.APPROVED
              and w.status in (com.heroweight.records.personal.RecordedStatus.STANDING,
                               com.heroweight.records.personal.RecordedStatus.REINSTATED)
            """)
    List<RecordSubmission> findStandingOn(String boardId);

    /** The accepted submissions of a player whose workout counts, on every board. */
    @Query("""
            select s from RecordSubmission s, RecordedWorkout w
            where w.id = s.workoutId and s.userId = :userId
              and s.status = com.heroweight.records.leaderboard.RecordSubmissionStatus.APPROVED
              and w.status in (com.heroweight.records.personal.RecordedStatus.STANDING,
                               com.heroweight.records.personal.RecordedStatus.REINSTATED)
            """)
    List<RecordSubmission> findStandingOf(UUID userId);

    /** Every video a player handed in, the first one first. */
    List<RecordSubmission> findByUserIdOrderByCreatedAtAscIdAsc(UUID userId);

    List<RecordSubmission> findByWorkoutIdAndStatus(UUID workoutId, RecordSubmissionStatus status);

    boolean existsByVideoId(UUID videoId);

    @Modifying
    @Query("delete from RecordSubmission s where s.userId = :userId")
    void deleteByUserId(UUID userId);
}

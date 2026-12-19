package com.heroweight.quests.play;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface QuestSubmissionRepository extends JpaRepository<QuestSubmission, UUID> {

    /** Every video a player handed in, the first one first. */
    List<QuestSubmission> findByUserIdOrderByCreatedAtAscIdAsc(UUID userId);

    boolean existsByVideoId(UUID videoId);

    @Modifying
    @Query("delete from QuestSubmission s where s.userId = :userId")
    void deleteByUserId(UUID userId);
}

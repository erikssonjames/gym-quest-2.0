package com.heroweight.quests.play;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ActivityRepository extends JpaRepository<Activity, UUID> {

    /** Every workout of a player that quests heard of with its sets, the earliest day first. */
    List<Activity> findByUserIdAndDayIsNotNullOrderByDay(UUID userId);

    @Modifying
    @Query("delete from Activity a where a.userId = :userId")
    void deleteByUserId(UUID userId);
}

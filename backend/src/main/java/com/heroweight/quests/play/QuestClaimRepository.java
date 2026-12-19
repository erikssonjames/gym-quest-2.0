package com.heroweight.quests.play;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface QuestClaimRepository extends JpaRepository<QuestClaim, UUID> {

    /** The claims of a player that stand. */
    List<QuestClaim> findByUserIdAndWithdrawnAtIsNull(UUID userId);

    /**
     * The claims of a player that stand and can still matter today: the ones of quests that are
     * done once, and the ones of days and weeks from this date on.
     */
    @Query("""
            select c from QuestClaim c
            where c.userId = :userId and c.withdrawnAt is null
              and (c.periodStart is null or c.periodStart >= :from)
            """)
    List<QuestClaim> findStanding(UUID userId, LocalDate from);

    @Modifying
    @Query("delete from QuestClaim c where c.userId = :userId")
    void deleteByUserId(UUID userId);
}

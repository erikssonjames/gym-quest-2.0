package com.heroweight.quests.play;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BadgeAwardRepository extends JpaRepository<BadgeAward, UUID> {

    /** The tiers of a player that stand. */
    List<BadgeAward> findByUserIdAndWithdrawnAtIsNull(UUID userId);

    @Modifying
    @Query("delete from BadgeAward a where a.userId = :userId")
    void deleteByUserId(UUID userId);
}

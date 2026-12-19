package com.heroweight.social.graph;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface BlockRepository extends JpaRepository<Block, UUID> {

    Optional<Block> findByBlockerIdAndBlockedId(UUID blockerId, UUID blockedId);

    /** Whom a player has blocked, the latest first. */
    List<Block> findByBlockerIdOrderByCreatedAtDescIdDesc(UUID blockerId);

    /** Every block a player is part of, on either side. */
    @Query("select b from Block b where b.blockerId = :userId or b.blockedId = :userId")
    List<Block> findInvolving(UUID userId);

    @Modifying
    @Query("delete from Block b where b.blockerId = :userId or b.blockedId = :userId")
    void deleteAllOf(UUID userId);
}

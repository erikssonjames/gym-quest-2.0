package com.gymquest.progression.ledger;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface XpEventRepository extends JpaRepository<XpEvent, UUID> {

    /** Every row written for one source: its awards and, if it was undone, their reversals. */
    List<XpEvent> findBySourceTypeAndSourceId(XpSource sourceType, UUID sourceId);

    /** The rows of one player for these sources. */
    List<XpEvent> findByUserIdAndSourceTypeAndSourceIdIn(UUID userId, XpSource sourceType, Collection<UUID> sourceIds);

    @Modifying
    @Query("delete from XpEvent e where e.userId = :userId")
    void deleteByUserId(UUID userId);
}

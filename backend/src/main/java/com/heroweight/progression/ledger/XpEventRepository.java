package com.heroweight.progression.ledger;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface XpEventRepository extends JpaRepository<XpEvent, UUID> {

    /** Every row written for one source: what it was paid or what is held, and what became of that. */
    List<XpEvent> findBySourceTypeAndSourceId(XpSource sourceType, UUID sourceId);

    /** The rows of one player for these sources. */
    List<XpEvent> findByUserIdAndSourceTypeAndSourceIdIn(UUID userId, XpSource sourceType, Collection<UUID> sourceIds);

    /**
     * What a player's sources of one type earned between two moments, before the day's limit: the
     * rows that pay or hold, of sources that still stand. A source with a reversal no longer counts.
     */
    @Query("""
            select coalesce(sum(e.amount + e.limitedBy), 0) from XpEvent e
            where e.userId = :userId and e.sourceType = :sourceType and e.kind in :earning
              and e.occurredAt >= :from and e.occurredAt < :to
              and not exists (
                  select 1 from XpEvent r
                  where r.sourceType = e.sourceType and r.sourceId = e.sourceId and r.kind = :reversal)
            """)
    long earnedBetween(
            UUID userId,
            XpSource sourceType,
            Collection<XpEventKind> earning,
            XpEventKind reversal,
            Instant from,
            Instant to);

    /**
     * What is held for a player right now: the holds of sources that were neither released nor
     * closed since.
     */
    @Query("""
            select coalesce(sum(e.amount), 0) from XpEvent e
            where e.userId = :userId and e.kind = :hold
              and not exists (
                  select 1 from XpEvent r
                  where r.sourceType = e.sourceType and r.sourceId = e.sourceId and r.kind in :settled)
            """)
    long heldFor(UUID userId, XpEventKind hold, Collection<XpEventKind> settled);

    @Modifying
    @Query("delete from XpEvent e where e.userId = :userId")
    void deleteByUserId(UUID userId);
}

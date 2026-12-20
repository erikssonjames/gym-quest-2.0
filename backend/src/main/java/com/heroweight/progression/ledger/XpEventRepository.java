package com.heroweight.progression.ledger;

import com.heroweight.training.Skill;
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

    /** What one kind of source paid in one skill, before a moment and between it and a later one. */
    record Earned(XpSource source, Skill skill, long before, long during) {}

    /**
     * What a player has been paid up to a moment, by when the thing that paid happened. A reversal has
     * the moment of what it reverses, so what was taken back is as if it had never been paid.
     */
    @Query("""
            select new com.heroweight.progression.ledger.XpEventRepository$Earned(
                e.sourceType, e.skill,
                sum(case when e.occurredAt < :from then e.amount else 0L end),
                sum(case when e.occurredAt < :from then 0L else e.amount end))
            from XpEvent e
            where e.userId = :userId and e.kind <> :hold and e.occurredAt < :to
            group by e.sourceType, e.skill
            """)
    List<Earned> earnedUntil(UUID userId, Instant from, Instant to, XpEventKind hold);

    @Modifying
    @Query("delete from XpEvent e where e.userId = :userId")
    void deleteByUserId(UUID userId);
}

package com.heroweight.coach.draft;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface CoachDraftRepository extends JpaRepository<CoachDraft, UUID> {

    /** How many of the free tries are used. One that failed is not. */
    @Query("select count(d) from CoachDraft d where d.userId = :userId and d.asMember = false and d.status <> FAILED")
    int countFree(UUID userId);

    @Query("""
            select count(d) from CoachDraft d
            where d.userId = :userId and d.asMember = true and d.status <> FAILED and d.createdAt > :since""")
    int countAsMember(UUID userId, Instant since);

    /** When the newest of those was asked for, after leaving out this many newer ones. */
    @Query("""
            select d.createdAt from CoachDraft d
            where d.userId = :userId and d.asMember = true and d.status <> FAILED and d.createdAt > :since
            order by d.createdAt desc limit 1 offset :newer""")
    Instant newestAsMember(UUID userId, Instant since, int newer);

    int countByUserIdAndCreatedAtAfter(UUID userId, Instant since);

    int countByCreatedAtAfter(Instant since);

    /** The last draft there is still something to see of. */
    @Query("""
            select d from CoachDraft d
            where d.userId = :userId and (d.status = WORKING or d.proposal is not null)
            order by d.createdAt desc limit 1""")
    Optional<CoachDraft> findLatest(UUID userId);

    /** Gives up on drafts nobody is building any more, because the service stopped while it was. */
    @Modifying
    @Query("""
            update CoachDraft d set d.status = FAILED, d.problem = NO_ANSWER, d.finishedAt = :now
            where d.status = WORKING and d.createdAt < :before""")
    int giveUp(Instant before, Instant now);

    @Modifying
    @Query("""
            update CoachDraft d set d.request = null, d.proposal = null
            where d.createdAt < :before and (d.request is not null or d.proposal is not null)""")
    int removeText(Instant before);

    @Modifying
    @Query("update CoachDraft d set d.request = null, d.proposal = null where d.userId = :userId")
    void removeTextOf(UUID userId);

    /** Stops the drafts of a player that are being built: what comes back for them is thrown away. */
    @Modifying
    @Query("""
            update CoachDraft d set d.status = FAILED, d.problem = NO_ANSWER, d.finishedAt = :now
            where d.userId = :userId and d.status = WORKING""")
    void stopAllOf(UUID userId, Instant now);

    @Modifying
    @Query("delete from CoachDraft d where d.userId = :userId")
    void deleteAllOf(UUID userId);
}

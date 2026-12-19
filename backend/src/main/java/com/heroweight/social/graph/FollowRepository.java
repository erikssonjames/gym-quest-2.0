package com.heroweight.social.graph;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FollowRepository extends JpaRepository<Follow, UUID> {

    Optional<Follow> findByFollowerIdAndFolloweeId(UUID followerId, UUID followeeId);

    /** Who follows a player, or has asked to, the latest first. */
    List<Follow> findByFolloweeIdAndStatusOrderByCreatedAtDescIdDesc(UUID followeeId, FollowStatus status, Limit limit);

    /** Whom a player follows, the latest first. */
    List<Follow> findByFollowerIdAndStatusOrderByCreatedAtDescIdDesc(UUID followerId, FollowStatus status, Limit limit);

    List<Follow> findByFolloweeIdAndStatus(UUID followeeId, FollowStatus status);

    long countByFolloweeIdAndStatus(UUID followeeId, FollowStatus status);

    long countByFollowerIdAndStatus(UUID followerId, FollowStatus status);

    /** Where one player stands to each of several others: the rows from them to these. */
    List<Follow> findByFollowerIdAndFolloweeIdIn(UUID followerId, Set<UUID> followeeIds);

    /** Everybody a player follows. */
    @Query("""
            select f.followeeId from Follow f
            where f.followerId = :followerId and f.status = com.heroweight.social.graph.FollowStatus.FOLLOWING
            """)
    Set<UUID> findFolloweeIds(UUID followerId);

    /** Ends what is between two players, in both directions. */
    @Modifying
    @Query("""
            delete from Follow f
            where (f.followerId = :one and f.followeeId = :other) or (f.followerId = :other and f.followeeId = :one)
            """)
    void deleteBetween(UUID one, UUID other);

    @Modifying
    @Query("delete from Follow f where f.followerId = :userId or f.followeeId = :userId")
    void deleteAllOf(UUID userId);
}

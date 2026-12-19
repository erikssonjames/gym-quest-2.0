package com.heroweight.notifications.inbox;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    boolean existsByUserIdAndDedupeKey(UUID userId, String dedupeKey);

    /** A player's notifications older than {@code before}, the newest first. */
    @Query("select n from Notification n where n.userId = :userId and n.id < :before order by n.id desc")
    List<Notification> findOlder(UUID userId, UUID before, Limit limit);

    long countByUserIdAndReadAtIsNull(UUID userId);

    /** Marks everything up to a notification as read. */
    @Modifying
    @Query("""
            update Notification n set n.readAt = :now
            where n.userId = :userId and n.readAt is null and n.id <= :upTo
            """)
    int markRead(UUID userId, UUID upTo, Instant now);

    @Modifying
    @Query("delete from Notification n where n.userId = :userId or n.actorId = :userId")
    void deleteAllOf(UUID userId);
}

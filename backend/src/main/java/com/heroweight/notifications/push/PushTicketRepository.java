package com.heroweight.notifications.push;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PushTicketRepository extends JpaRepository<PushTicket, UUID> {

    /** The pushes sent before a moment, the oldest first. */
    List<PushTicket> findBySentAtBeforeOrderBySentAt(Instant before, Limit limit);

    @Modifying
    @Query("delete from PushTicket t where t.sentAt < :before")
    int deleteSentBefore(Instant before);
}

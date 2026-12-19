package com.heroweight.social.graph;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SocialPlayerRepository extends JpaRepository<SocialPlayer, UUID> {

    /** Which of these players have a private account. */
    @Query("select p.id from SocialPlayer p where p.privateAccount = true and p.id in :userIds")
    Set<UUID> findPrivateAmong(Collection<UUID> userIds);
}

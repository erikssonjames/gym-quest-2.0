package com.heroweight.social.feed;

import com.heroweight.social.ReactionKind;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ReactionRepository extends JpaRepository<Reaction, UUID> {

    /** How many reactions of one kind a post has. */
    interface Count {
        UUID getPostId();

        ReactionKind getKind();

        long getCount();
    }

    Optional<Reaction> findByPostIdAndUserId(UUID postId, UUID userId);

    /** One player's reactions to these posts. */
    List<Reaction> findByUserIdAndPostIdIn(UUID userId, Collection<UUID> postIds);

    @Query("""
            select r.postId as postId, r.kind as kind, count(r) as count
            from Reaction r where r.postId in :postIds
            group by r.postId, r.kind
            """)
    List<Count> countByPost(Collection<UUID> postIds);

    @Modifying
    @Query("delete from Reaction r where r.userId = :userId")
    void deleteByUserId(UUID userId);
}

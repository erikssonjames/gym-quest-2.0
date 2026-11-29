package com.gymquest.social.feed;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

    /** How many comments a post has. */
    interface Count {
        UUID getPostId();

        long getCount();
    }

    /** The comments under a post that are still there, the latest first. */
    List<Comment> findByPostIdAndRemovedAtIsNullOrderByCreatedAtDescIdDesc(UUID postId, Limit limit);

    @Query("""
            select c.postId as postId, count(c) as count
            from Comment c where c.postId in :postIds and c.removedAt is null
            group by c.postId
            """)
    List<Count> countByPost(Collection<UUID> postIds);

    long countByUserIdAndCreatedAtAfter(UUID userId, Instant after);

    @Modifying
    @Query("delete from Comment c where c.userId = :userId")
    void deleteByUserId(UUID userId);
}

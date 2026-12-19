package com.heroweight.social.feed;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PostRepository extends JpaRepository<Post, UUID> {

    Optional<Post> findByKindAndSubjectId(PostKind kind, UUID subjectId);

    /**
     * The posts of these authors that are on the feed, the newest first, older than the post
     * {@code before}. A post is on the feed while nobody took it off and what it rests on holds.
     */
    @Query("""
            select p from Post p
            where p.userId in :authors and p.removedAt is null and p.id < :before
              and not exists (select w from Withheld w where w.id = p.subjectId or w.id = p.workoutId)
            order by p.id desc
            """)
    List<Post> findShown(Collection<UUID> authors, UUID before, Limit limit);

    /** One post, if it is on the feed. */
    @Query("""
            select p from Post p
            where p.id = :id and p.removedAt is null
              and not exists (select w from Withheld w where w.id = p.subjectId or w.id = p.workoutId)
            """)
    Optional<Post> findShown(UUID id);

    @Modifying
    @Query("delete from Post p where p.userId = :userId")
    void deleteByUserId(UUID userId);
}

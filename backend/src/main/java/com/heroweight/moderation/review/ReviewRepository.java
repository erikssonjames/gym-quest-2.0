package com.heroweight.moderation.review;

import com.heroweight.moderation.ReviewKind;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    Optional<Review> findByKindAndSubjectId(ReviewKind kind, UUID subjectId);

    /** The reviews in this status, the one that has waited longest first. */
    List<Review> findByStatusOrderByOpenedAtAscIdAsc(ReviewStatus status, Limit limit);

    /** The reviews a person decided, the latest decision first. */
    @Query("""
            select r from Review r
            where r.decidedAt is not null
            order by r.decidedAt desc, r.id desc
            """)
    List<Review> findDecided(Limit limit);

    /** The same, from the review decided before the one decided at {@code at} under the id {@code id}. */
    @Query("""
            select r from Review r
            where r.decidedAt is not null
              and (r.decidedAt < :at or (r.decidedAt = :at and r.id < :id))
            order by r.decidedAt desc, r.id desc
            """)
    List<Review> findDecidedBefore(Instant at, UUID id, Limit limit);

    @Modifying
    @Query("delete from Review r where r.userId = :userId")
    void deleteByUserId(UUID userId);
}

package com.gymquest.moderation.review;

import com.gymquest.moderation.ReviewKind;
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

    @Modifying
    @Query("delete from Review r where r.userId = :userId")
    void deleteByUserId(UUID userId);
}

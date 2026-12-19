package com.heroweight.media.video;

import com.heroweight.moderation.ReviewKind;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VideoRepository extends JpaRepository<Video, UUID> {

    List<Video> findByUserId(UUID userId);

    /** How many videos a player started uploading since some moment. */
    long countByUserIdAndCreatedAtAfter(UUID userId, Instant since);

    /**
     * What the videos of all players take up. One that is still being uploaded counts as the size
     * it was announced with, so that uploads running at once cannot pass a limit together.
     */
    @Query("select coalesce(sum(v.sizeBytes), 0) from Video v")
    long storedBytes();

    Optional<Video> findByReviewKindAndReviewSubjectId(ReviewKind kind, UUID subjectId);

    /**
     * The videos that wait for their check, the one that has waited longest first: uploaded ones,
     * and ones whose check started before {@code stale} and never finished.
     */
    @Query("""
            select v.id from Video v
            where v.status = com.heroweight.media.video.VideoStatus.UPLOADED
               or (v.status = com.heroweight.media.video.VideoStatus.CHECKING and v.checkStartedAt < :stale)
            order by v.uploadedAt, v.id
            """)
    List<UUID> findToCheck(Instant stale, Limit limit);

    /** The videos whose time is up. */
    List<Video> findByDeleteAfterLessThanEqualOrderByDeleteAfter(Instant now, Limit limit);
}

package com.heroweight.moderation.review;

import com.heroweight.identity.UserDirectory;
import com.heroweight.moderation.ReviewDecided;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.ReviewRequested;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The review queue: everything that waits for a person, whichever module asked. A review is opened
 * once per subject and decided once. Opening and withdrawing follow events, which can arrive twice
 * and in either order; both do nothing the second time.
 */
@Service
public class Reviews {

    private static final Logger log = LoggerFactory.getLogger(Reviews.class);

    /** As many open reviews as one answer lists. */
    static final int MAX_LISTED = 100;

    /**
     * An open review as a reviewer reads it.
     *
     * @param username the name its player goes by, or null if they have not picked one
     */
    public record Waiting(Review review, String username) {}

    /** As many decided reviews as one answer lists. */
    static final int DECIDED_PAGE_SIZE = 30;

    /**
     * A review that was decided, as somebody reads it afterwards.
     *
     * @param username the name its player goes by, or null if they have not picked one
     * @param reviewer the name of who decided, or null if they have none or their account is gone
     */
    public record Decided(Review review, String username, String reviewer) {}

    /**
     * One stretch of the decided reviews.
     *
     * @param next what to ask for the stretch after it with, or null at the end
     */
    public record History(List<Decided> reviews, UUID next) {}

    private final ReviewRepository reviews;
    private final UserDirectory users;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Reviews(
            ReviewRepository reviews,
            UserDirectory users,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.reviews = reviews;
        this.users = users;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** Puts a thing into the queue, unless it is there already or was withdrawn before it arrived. */
    @Transactional
    public void open(ReviewRequested request) {
        locks.lock(request.subjectId());
        if (reviews.findByKindAndSubjectId(request.kind(), request.subjectId()).isPresent()) {
            return;
        }
        reviews.save(new Review(
                Ids.newId(),
                request.kind(),
                request.subjectId(),
                request.userId(),
                request.occurredAt(),
                request.summary(),
                request.notes(),
                request.videoId(),
                clock.instant()));
        log.atInfo()
                .addKeyValue("reviewKind", request.kind())
                .addKeyValue("subjectId", request.subjectId())
                .log("review opened");
    }

    /**
     * Takes a thing out of the queue undecided. A review that was decided already stays as it is.
     * If the request has not arrived yet, a row is left in its place so that it opens nothing.
     */
    @Transactional
    public void withdraw(ReviewKind kind, UUID subjectId, UUID userId) {
        locks.lock(subjectId);
        Optional<Review> known = reviews.findByKindAndSubjectId(kind, subjectId);
        if (known.isEmpty()) {
            reviews.save(Review.withdrawnUnseen(Ids.newId(), kind, subjectId, userId, clock.instant()));
            return;
        }
        if (known.get().isOpen()) {
            known.get().withdraw();
            log.atInfo()
                    .addKeyValue("reviewKind", kind)
                    .addKeyValue("subjectId", subjectId)
                    .log("review withdrawn");
        }
    }

    /** What waits for a reviewer, the one that has waited longest first. */
    @Transactional(readOnly = true)
    public List<Waiting> waiting() {
        List<Review> open = reviews.findByStatusOrderByOpenedAtAscIdAsc(ReviewStatus.OPEN, Limit.of(MAX_LISTED));
        Map<UUID, String> usernames =
                users.usernamesOf(open.stream().map(Review::getUserId).collect(Collectors.toSet()));
        return open.stream()
                .map(review -> new Waiting(review, usernames.get(review.getUserId())))
                .toList();
    }

    /**
     * What was decided, the latest decision first, a stretch at a time. A review that was
     * withdrawn undecided is not part of it: nobody decided anything. Neither is one about an
     * account that was erased since, because its reviews went with it.
     */
    @Transactional(readOnly = true)
    public History decided(UUID before) {
        // One more than a stretch, to know whether there is another.
        Limit limit = Limit.of(DECIDED_PAGE_SIZE + 1);
        List<Review> found;
        if (before == null) {
            found = reviews.findDecided(limit);
        } else {
            Review from = reviews.findById(before)
                    .filter(review -> review.getDecidedAt() != null)
                    .orElseThrow(Reviews::noSuchReview);
            found = reviews.findDecidedBefore(from.getDecidedAt(), from.getId(), limit);
        }
        boolean more = found.size() > DECIDED_PAGE_SIZE;
        List<Review> page = more ? found.subList(0, DECIDED_PAGE_SIZE) : found;
        Set<UUID> named = new HashSet<>();
        page.forEach(review -> {
            named.add(review.getUserId());
            named.add(review.getDecidedBy());
        });
        Map<UUID, String> usernames = users.usernamesOf(named);
        return new History(
                page.stream()
                        .map(review -> new Decided(
                                review, usernames.get(review.getUserId()), usernames.get(review.getDecidedBy())))
                        .toList(),
                more ? page.getLast().getId() : null);
    }

    /**
     * Records a reviewer's decision and tells the module that asked. Deciding the same way twice is
     * fine; a review that was decided otherwise, or withdrawn, is closed.
     */
    @Transactional
    public void decide(UUID reviewer, UUID reviewId, boolean approved, String note) {
        UUID subjectId = reviews.findById(reviewId).map(Review::getSubjectId).orElseThrow(Reviews::noSuchReview);
        // The thing may be withdrawn at this moment.
        locks.lock(subjectId);
        Review review = reviews.findById(reviewId).orElseThrow(Reviews::noSuchReview);

        ReviewStatus decided = approved ? ReviewStatus.APPROVED : ReviewStatus.REJECTED;
        if (review.getStatus() == decided) {
            return;
        }
        if (!review.isOpen()) {
            throw new ApiException(HttpStatus.CONFLICT, "review_closed", "That review is no longer open.");
        }

        String written = note == null || note.isBlank() ? null : note.strip();
        review.decide(approved, reviewer, written, clock.instant());
        publisher.publishEvent(new ReviewDecided(
                review.getKind(),
                review.getSubjectId(),
                review.getUserId(),
                approved,
                reviewer,
                written,
                review.getVideoId()));
        log.atInfo()
                .addKeyValue("reviewId", reviewId)
                .addKeyValue("reviewKind", review.getKind())
                .addKeyValue("subjectId", review.getSubjectId())
                .addKeyValue("reviewedUserId", review.getUserId())
                .addKeyValue("approved", approved)
                .log("review decided");
    }

    /** Removes every review about a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        reviews.deleteByUserId(userId);
    }

    private static ApiException noSuchReview() {
        return new ApiException(HttpStatus.NOT_FOUND, "review_not_found", "There is no such review.");
    }
}

package com.heroweight.social.report;

import com.heroweight.identity.Face;
import com.heroweight.identity.UserDirectory;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.ReviewRequested;
import com.heroweight.moderation.ReviewWithdrawn;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.social.ContentRemoved;
import com.heroweight.social.ReportAnswered;
import com.heroweight.social.ReportSubject;
import com.heroweight.social.config.SocialProperties;
import com.heroweight.social.feed.Comment;
import com.heroweight.social.feed.CommentRepository;
import com.heroweight.social.feed.Post;
import com.heroweight.social.feed.PostRepository;
import com.heroweight.social.feed.RemovedBy;
import com.heroweight.social.graph.Graph;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What players report about each other. A report goes into moderation's review queue, described
 * in sentences, and a reviewer upholds it or dismisses it.
 *
 * <p>A post or a comment does not change, so it is decided about once: everybody's report of the
 * same one is one review, and upholding it removes the thing. A player can do something new
 * tomorrow, so every report of a player is a review of its own, and upholding it does nothing by
 * itself: the reviewer has the sanctions for that.
 */
@Service
public class Reports {

    private static final Logger log = LoggerFactory.getLogger(Reports.class);

    private final ReportRepository reports;
    private final PostRepository posts;
    private final CommentRepository comments;
    private final Graph graph;
    private final UserDirectory users;
    private final SocialProperties properties;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Reports(
            ReportRepository reports,
            PostRepository posts,
            CommentRepository comments,
            Graph graph,
            UserDirectory users,
            SocialProperties properties,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.reports = reports;
        this.posts = posts;
        this.comments = comments;
        this.graph = graph;
        this.users = users;
        this.properties = properties;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** What was reported, as the reviewer gets to read it. */
    private record Reported(UUID userId, Instant occurredAt, String thing, List<String> notes, String upheld) {}

    /**
     * Reports a post, a comment or a player. The phone names the report, so sending it again
     * changes nothing, and neither does reporting the same thing a second time.
     */
    @Transactional
    public void report(
            UUID reporterId, UUID reportId, ReportSubject subjectKind, UUID subjectId, ReportReason reason, String note) {
        locks.lock(reportId);
        Optional<Report> sent = reports.findById(reportId);
        if (sent.isPresent()) {
            Report known = sent.get();
            if (!known.getReporterId().equals(reporterId)
                    || known.getSubjectKind() != subjectKind
                    || !known.getSubjectId().equals(subjectId)) {
                throw new ApiException(
                        HttpStatus.CONFLICT, "report_mismatch", "That is not what was reported under this id.");
            }
            return;
        }
        // One report of a player at a time, so that the checks below hold.
        locks.lock(reporterId);
        Reported reported = find(reporterId, subjectKind, subjectId);
        if (reported.userId().equals(reporterId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "cannot_report_self", "You cannot report yourself.");
        }
        if (reports.findByReporterIdAndSubjectKindAndSubjectId(reporterId, subjectKind, subjectId).isPresent()) {
            return;
        }
        Instant now = clock.instant();
        if (reports.countByReporterIdAndCreatedAtAfter(reporterId, now.minus(Duration.ofDays(1)))
                >= properties.reportsPerDay()) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS, "too_many_reports", "That is enough reports for one day.");
        }
        String written = note == null || note.isBlank() ? null : note.strip();
        reports.save(new Report(reportId, reporterId, subjectKind, subjectId, reported.userId(), reason, written, now));

        List<String> notes = new ArrayList<>(reported.notes());
        String reporter = users.usernamesOf(List.of(reporterId)).get(reporterId);
        notes.add(reporter == null ? "Reported by a player without a username." : "Reported by %s.".formatted(reporter));
        if (written != null) {
            notes.add("They wrote: \"%s\"".formatted(written));
        }
        notes.add(reported.upheld());
        publisher.publishEvent(new ReviewRequested(
                ReviewKind.REPORT,
                // A post or a comment is decided about once, a player every time.
                subjectKind == ReportSubject.PLAYER ? reportId : subjectId,
                reported.userId(),
                reported.occurredAt(),
                "%s was reported: %s.".formatted(reported.thing(), reason.inWords()),
                notes,
                null));
        log.atInfo()
                .addKeyValue("reportId", reportId)
                .addKeyValue("reportSubject", subjectKind)
                .addKeyValue("subjectId", subjectId)
                .addKeyValue("reportedUserId", reported.userId())
                .log("reported");
    }

    /**
     * A reviewer decided. Upheld, a post or a comment that was reported is removed, and whoever
     * it belonged to hears of it. Everybody whose report was still waiting hears how it went.
     */
    @Transactional
    public void decide(UUID subjectId, boolean upheld) {
        locks.lock(subjectId);
        Instant now = clock.instant();
        ReportStatus status = upheld ? ReportStatus.UPHELD : ReportStatus.DISMISSED;
        Optional<Report> ofPlayer = reports.findById(subjectId);
        if (ofPlayer.isPresent()) {
            answer(ofPlayer.get(), status, now);
            return;
        }
        reports.findBySubjectIdAndSubjectKindIn(subjectId, List.of(ReportSubject.POST, ReportSubject.COMMENT))
                .forEach(report -> answer(report, status, now));
        if (upheld) {
            posts.findById(subjectId)
                    // Told once: a decision heard twice finds the post taken off by a reviewer already.
                    .filter(post -> post.getRemovedBy() != RemovedBy.REVIEWER)
                    .ifPresent(post -> {
                        post.remove(RemovedBy.REVIEWER, now);
                        publisher.publishEvent(new ContentRemoved(
                                ReportSubject.POST, subjectId, post.getUserId(), null, post.getHeadline()));
                    });
            comments.findById(subjectId)
                    .filter(comment -> comment.remove(RemovedBy.REVIEWER, now))
                    .ifPresent(comment -> publisher.publishEvent(new ContentRemoved(
                            ReportSubject.COMMENT,
                            subjectId,
                            comment.getUserId(),
                            comment.getPostId(),
                            comment.getBody())));
        }
        log.atInfo().addKeyValue("subjectId", subjectId).addKeyValue("upheld", upheld).log("report decided");
    }

    /** Closes a report that was waiting, and tells whoever made it. One that is closed already stays as it is. */
    private void answer(Report report, ReportStatus status, Instant now) {
        if (report.close(status, now)) {
            publisher.publishEvent(new ReportAnswered(
                    report.getId(), report.getReporterId(), report.getSubjectKind(), status == ReportStatus.UPHELD));
        }
    }

    /**
     * A post or a comment was removed by somebody other than a reviewer. Reports of it that still
     * wait have nothing left to decide, and leave the queue.
     */
    @Transactional
    public void withdraw(ReportSubject subjectKind, UUID subjectId, UUID reportedUserId) {
        List<Report> open = reports.findBySubjectKindAndSubjectIdAndStatus(subjectKind, subjectId, ReportStatus.OPEN);
        if (open.isEmpty()) {
            return;
        }
        Instant now = clock.instant();
        open.forEach(report -> report.close(ReportStatus.CLOSED, now));
        publisher.publishEvent(new ReviewWithdrawn(ReviewKind.REPORT, subjectId, reportedUserId));
    }

    /** Removes the reports a user made and the ones about them, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        reports.deleteAllOf(userId);
    }

    /** Looks up what is reported. Only what the reporter can see can be reported. */
    private Reported find(UUID reporterId, ReportSubject subjectKind, UUID subjectId) {
        return switch (subjectKind) {
            case POST -> {
                Post post = posts.findShown(subjectId)
                        .filter(found -> graph.canRead(reporterId, found.getUserId()))
                        .orElseThrow(() ->
                                new ApiException(HttpStatus.NOT_FOUND, "post_not_found", "There is no such post."));
                List<String> notes = new ArrayList<>();
                notes.add("The post says: \"%s\"".formatted(post.getHeadline()));
                if (!post.getLines().isEmpty()) {
                    notes.add("It goes on: \"%s\"".formatted(String.join("; ", post.getLines())));
                }
                yield new Reported(
                        post.getUserId(),
                        post.getCreatedAt(),
                        "A post",
                        notes,
                        "Upholding the report takes the post off the feed.");
            }
            case COMMENT -> {
                Comment comment = comments.findById(subjectId)
                        .filter(found -> !found.isRemoved())
                        .orElseThrow(Reports::noSuchComment);
                Post post = posts.findShown(comment.getPostId())
                        .filter(found -> graph.canRead(reporterId, found.getUserId()))
                        .orElseThrow(Reports::noSuchComment);
                yield new Reported(
                        comment.getUserId(),
                        comment.getCreatedAt(),
                        "A comment",
                        List.of(
                                "The comment says: \"%s\"".formatted(comment.getBody()),
                                "It was written under the post \"%s\"".formatted(post.getHeadline())),
                        "Upholding the report removes the comment.");
            }
            case PLAYER -> {
                // Fails for a player the reporter cannot know of.
                graph.tie(reporterId, subjectId);
                yield new Reported(
                        subjectId,
                        null,
                        "A player",
                        users.facesOf(List.of(subjectId)).getOrDefault(subjectId, Face.NONE).pictureId() == null
                                ? List.of()
                                : List.of("They have a profile picture. It is on their page, and can be taken down there."),
                        "Upholding the report does nothing by itself. Sanction the player from their page.");
            }
        };
    }

    private static ApiException noSuchComment() {
        return new ApiException(HttpStatus.NOT_FOUND, "comment_not_found", "There is no such comment.");
    }
}

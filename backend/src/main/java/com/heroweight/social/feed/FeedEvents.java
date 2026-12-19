package com.heroweight.social.feed;

import com.heroweight.identity.AccountPurged;
import com.heroweight.integrity.WorkoutReinstated;
import com.heroweight.integrity.WorkoutReviewed;
import com.heroweight.integrity.WorkoutRevoked;
import com.heroweight.moderation.ReviewDecided;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.platform.LogKeys;
import com.heroweight.progression.LevelReached;
import com.heroweight.quests.RewardEarned;
import com.heroweight.quests.RewardWithdrawn;
import com.heroweight.records.LeaderboardEntered;
import com.heroweight.records.RecordsBroken;
import com.heroweight.social.graph.Graph;
import com.heroweight.social.report.Reports;
import com.heroweight.training.WorkoutDeleted;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What the feed does when other modules report something. A milestone becomes a post. A workout
 * or a reward that stops holding is written down, so that posts about it are no longer shown; a
 * workout that counts again is struck from that list. A reviewer's decision about a report removes
 * what was reported, or leaves it. A purged account is erased.
 *
 * <p>Each of these can be heard twice and gives the same result the second time, and the end of a
 * thing can be heard before the thing itself.
 */
@Component
class FeedEvents {

    private static final Logger log = LoggerFactory.getLogger(FeedEvents.class);

    private final Posting posting;
    private final Feed feed;
    private final Reports reports;
    private final Graph graph;

    FeedEvents(Posting posting, Feed feed, Reports reports, Graph graph) {
        this.posting = posting;
        this.feed = feed;
        this.reports = reports;
        this.graph = graph;
    }

    @ApplicationModuleListener
    void on(LevelReached event) {
        as(event.userId(), () -> posting.levelReached(event));
    }

    @ApplicationModuleListener
    void on(RewardEarned event) {
        as(event.userId(), () -> posting.rewardEarned(event));
    }

    @ApplicationModuleListener
    void on(RewardWithdrawn event) {
        as(event.userId(), () -> posting.withhold(event.rewardId(), event.userId(), Withheld.Reason.WITHDRAWN));
    }

    @ApplicationModuleListener
    void on(RecordsBroken event) {
        as(event.userId(), () -> posting.recordsBroken(event));
    }

    @ApplicationModuleListener
    void on(LeaderboardEntered event) {
        as(event.userId(), () -> posting.leaderboardEntered(event));
    }

    @ApplicationModuleListener
    void on(WorkoutDeleted event) {
        as(event.userId(), () -> posting.withhold(event.workoutId(), event.userId(), Withheld.Reason.DELETED));
    }

    /** Held XP that a reviewer turned down: the workout never counts. One that was let through needs nothing. */
    @ApplicationModuleListener
    void on(WorkoutReviewed event) {
        if (!event.approved()) {
            as(event.userId(), () -> posting.withhold(event.workoutId(), event.userId(), Withheld.Reason.REJECTED));
        }
    }

    @ApplicationModuleListener
    void on(WorkoutRevoked event) {
        as(event.userId(), () -> posting.withhold(event.workoutId(), event.userId(), Withheld.Reason.REVOKED));
    }

    @ApplicationModuleListener
    void on(WorkoutReinstated event) {
        as(event.userId(), () -> posting.release(event.workoutId()));
    }

    /** A reviewer decided about a report. Other kinds of review are somebody else's. */
    @ApplicationModuleListener
    void on(ReviewDecided event) {
        if (event.kind() == ReviewKind.REPORT) {
            as(event.userId(), () -> reports.decide(event.subjectId(), event.approved()));
        }
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            reports.eraseAllOf(event.userId());
            feed.eraseAllOf(event.userId());
            posting.eraseAllOf(event.userId());
            graph.eraseAllOf(event.userId());
            log.info("social data erased");
        });
    }

    /** Runs the handling of an event with the user it is about in the log keys. */
    private static void as(UUID userId, Runnable handling) {
        MDC.put(LogKeys.USER_ID, userId.toString());
        try {
            handling.run();
        } finally {
            MDC.remove(LogKeys.USER_ID);
        }
    }
}

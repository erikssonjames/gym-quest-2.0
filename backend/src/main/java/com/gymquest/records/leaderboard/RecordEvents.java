package com.gymquest.records.leaderboard;

import com.gymquest.identity.AccountPurged;
import com.gymquest.integrity.WorkoutAssessed;
import com.gymquest.integrity.WorkoutReinstated;
import com.gymquest.integrity.WorkoutReviewed;
import com.gymquest.integrity.WorkoutRevoked;
import com.gymquest.moderation.ReviewDecided;
import com.gymquest.moderation.ReviewKind;
import com.gymquest.platform.LogKeys;
import com.gymquest.records.RecordsBroken;
import com.gymquest.records.personal.InWords;
import com.gymquest.records.personal.PersonalRecords;
import com.gymquest.records.personal.RecordBook;
import com.gymquest.training.WorkoutDeleted;
import com.gymquest.training.WorkoutFinished;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What records do when other modules report something. Training tells of a finished workout's
 * sets, and integrity of whether the workout counts: assessed, let through or turned down by a
 * reviewer, revoked, reinstated. A deleted workout stops counting for good. A reviewer's decision
 * about a video settles its place on a leaderboard, and a purged account is erased.
 *
 * <p>Each of these can be heard twice and gives the same result the second time. Records are
 * worked out from the workouts that count when they are asked for, so a workout that starts or
 * stops counting needs nothing more done here, except for the videos of its sets that still wait
 * for a reviewer: those leave the queue with it. A workout that starts counting and set records is
 * announced to the other modules.
 */
@Component
class RecordEvents {

    private static final Logger log = LoggerFactory.getLogger(RecordEvents.class);

    private final RecordBook book;
    private final PersonalRecords personal;
    private final Leaderboards leaderboards;
    private final ApplicationEventPublisher publisher;

    RecordEvents(
            RecordBook book, PersonalRecords personal, Leaderboards leaderboards, ApplicationEventPublisher publisher) {
        this.book = book;
        this.personal = personal;
        this.leaderboards = leaderboards;
        this.publisher = publisher;
    }

    @ApplicationModuleListener
    void on(WorkoutFinished event) {
        as(event.userId(), () -> {
            if (book.finished(event)) {
                announce(event.userId(), event.workoutId());
            }
        });
    }

    @ApplicationModuleListener
    void on(WorkoutAssessed event) {
        as(event.userId(), () -> {
            if (book.assessed(event)) {
                announce(event.userId(), event.workoutId());
            }
        });
    }

    @ApplicationModuleListener
    void on(WorkoutReviewed event) {
        as(event.userId(), () -> {
            if (book.review(event.userId(), event.workoutId(), event.approved())) {
                announce(event.userId(), event.workoutId());
            }
        });
    }

    @ApplicationModuleListener
    void on(WorkoutRevoked event) {
        as(event.userId(), () -> {
            if (book.revoke(event.userId(), event.workoutId())) {
                leaderboards.withdrawPending(event.userId(), event.workoutId());
            }
        });
    }

    @ApplicationModuleListener
    void on(WorkoutReinstated event) {
        as(event.userId(), () -> {
            if (book.reinstate(event.userId(), event.workoutId())) {
                announce(event.userId(), event.workoutId());
            }
        });
    }

    @ApplicationModuleListener
    void on(WorkoutDeleted event) {
        as(event.userId(), () -> {
            if (book.delete(event.userId(), event.workoutId())) {
                leaderboards.withdrawPending(event.userId(), event.workoutId());
            }
        });
    }

    /** A reviewer decided about a video for a leaderboard. Other kinds of review are somebody else's. */
    @ApplicationModuleListener
    void on(ReviewDecided event) {
        if (event.kind() == ReviewKind.RECORD_VIDEO) {
            as(
                    event.userId(),
                    () -> leaderboards.decide(event.userId(), event.subjectId(), event.approved(), event.note()));
        }
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            leaderboards.eraseAllOf(event.userId());
            book.eraseAllOf(event.userId());
            log.info("record data erased");
        });
    }

    /** A workout counts from now on. If it set records, the other modules hear of them. */
    private void announce(UUID userId, UUID workoutId) {
        List<String> broken =
                personal.brokenBy(userId, workoutId).stream().map(InWords::broken).toList();
        if (broken.isEmpty()) {
            return;
        }
        book.counting(userId, workoutId)
                .ifPresent(workout ->
                        publisher.publishEvent(new RecordsBroken(workoutId, userId, workout.getOccurredAt(), broken)));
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

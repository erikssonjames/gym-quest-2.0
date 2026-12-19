package com.heroweight.integrity.assessment;

import com.heroweight.identity.AccountPurged;
import com.heroweight.moderation.ReviewDecided;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.SanctionImposed;
import com.heroweight.moderation.SanctionKind;
import com.heroweight.moderation.SanctionLifted;
import com.heroweight.platform.LogKeys;
import com.heroweight.training.WorkoutDeleted;
import com.heroweight.training.WorkoutFinished;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What integrity does when other modules report something: a finished workout is assessed, a
 * deleted one is taken out of its player's history, a reviewer's decision about held XP is passed
 * on, a workout whose XP a reviewer took back stops counting, a purged account is erased. Each of these can
 * be heard twice and gives the same result the second time. They can also be heard out of order (a
 * workout deleted before it was assessed), which {@link Assessments} copes with.
 */
@Component
class IntegrityEvents {

    private static final Logger log = LoggerFactory.getLogger(IntegrityEvents.class);

    private final Assessments assessments;

    IntegrityEvents(Assessments assessments) {
        this.assessments = assessments;
    }

    @ApplicationModuleListener
    void on(WorkoutFinished event) {
        as(event.userId(), () -> assessments.assess(event));
    }

    @ApplicationModuleListener
    void on(WorkoutDeleted event) {
        as(event.userId(), () -> assessments.forget(event.userId(), event.workoutId()));
    }

    /** A reviewer decided about held XP. Other kinds of review are somebody else's. */
    @ApplicationModuleListener
    void on(ReviewDecided event) {
        if (event.kind() == ReviewKind.HELD_XP) {
            as(
                    event.userId(),
                    () -> assessments.review(
                            event.userId(), event.subjectId(), event.approved(), event.reviewerId(), event.note()));
        }
    }

    /** A reviewer took the XP of a workout back. Other sanctions are not about workouts. */
    @ApplicationModuleListener
    void on(SanctionImposed event) {
        if (event.kind() == SanctionKind.XP_REVERSAL) {
            as(event.userId(), () -> assessments.revoke(event.userId(), event.workoutId()));
        }
    }

    @ApplicationModuleListener
    void on(SanctionLifted event) {
        if (event.kind() == SanctionKind.XP_REVERSAL) {
            as(event.userId(), () -> assessments.reinstate(event.userId(), event.workoutId()));
        }
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            assessments.eraseAllOf(event.userId());
            log.info("integrity data erased");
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

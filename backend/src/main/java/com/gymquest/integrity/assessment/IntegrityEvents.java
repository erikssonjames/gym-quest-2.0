package com.gymquest.integrity.assessment;

import com.gymquest.identity.AccountPurged;
import com.gymquest.platform.LogKeys;
import com.gymquest.training.WorkoutDeleted;
import com.gymquest.training.WorkoutFinished;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What integrity does when other modules report something: a finished workout is assessed, a
 * deleted one is taken out of its player's history, a purged account is erased. Each of these can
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

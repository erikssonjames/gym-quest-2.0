package com.gymquest.progression.ledger;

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
 * What happens to the ledger when other modules report something: a finished workout is paid, a
 * deleted one is taken back, a purged account is erased. Each of these can be heard twice and gives
 * the same result the second time. They can also be heard out of order (a workout deleted before
 * it was paid), which {@link Ledger} copes with.
 */
@Component
class LedgerEvents {

    private static final Logger log = LoggerFactory.getLogger(LedgerEvents.class);

    private final Ledger ledger;

    LedgerEvents(Ledger ledger) {
        this.ledger = ledger;
    }

    @ApplicationModuleListener
    void on(WorkoutFinished event) {
        as(event.userId(), () -> ledger.payWorkout(event));
    }

    @ApplicationModuleListener
    void on(WorkoutDeleted event) {
        as(event.userId(), () -> ledger.reverseWorkout(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            ledger.eraseAllOf(event.userId());
            log.info("progression data erased");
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

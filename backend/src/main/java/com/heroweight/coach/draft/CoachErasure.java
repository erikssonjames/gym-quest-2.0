package com.heroweight.coach.draft;

import com.heroweight.identity.AccountPurged;
import com.heroweight.platform.LogKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Erases what a purged account asked the AI for. Hearing about the same account twice is harmless,
 * because the second time nothing is left.
 */
@Component
class CoachErasure {

    private static final Logger log = LoggerFactory.getLogger(CoachErasure.class);

    private final CoachDesk desk;

    CoachErasure(CoachDesk desk) {
        this.desk = desk;
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        MDC.put(LogKeys.USER_ID, event.userId().toString());
        try {
            desk.eraseAllOf(event.userId());
            log.info("workouts built with AI erased");
        } finally {
            MDC.remove(LogKeys.USER_ID);
        }
    }
}

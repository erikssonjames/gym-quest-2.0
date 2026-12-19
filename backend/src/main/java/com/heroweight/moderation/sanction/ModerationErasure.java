package com.heroweight.moderation.sanction;

import com.heroweight.identity.AccountPurged;
import com.heroweight.moderation.review.Reviews;
import com.heroweight.platform.LogKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Erases what moderation holds about an account that was purged: the reviews about it and its
 * sanctions. Hearing about the same account twice is harmless, because the second time nothing is
 * left.
 */
@Component
class ModerationErasure {

    private static final Logger log = LoggerFactory.getLogger(ModerationErasure.class);

    private final Reviews reviews;
    private final Sanctions sanctions;

    ModerationErasure(Reviews reviews, Sanctions sanctions) {
        this.reviews = reviews;
        this.sanctions = sanctions;
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        MDC.put(LogKeys.USER_ID, event.userId().toString());
        try {
            reviews.eraseAllOf(event.userId());
            sanctions.eraseAllOf(event.userId());
            log.info("moderation data erased");
        } finally {
            MDC.remove(LogKeys.USER_ID);
        }
    }
}

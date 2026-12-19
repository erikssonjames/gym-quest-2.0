package com.heroweight.moderation.review;

import com.heroweight.moderation.ReviewRequested;
import com.heroweight.moderation.ReviewWithdrawn;
import com.heroweight.platform.LogKeys;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * How things get into the queue and out of it undecided: other modules ask with an event. Each of
 * these can be heard twice, and a withdrawal can overtake its request; {@link Reviews} copes with
 * both.
 */
@Component
class ReviewEvents {

    private final Reviews reviews;

    ReviewEvents(Reviews reviews) {
        this.reviews = reviews;
    }

    @ApplicationModuleListener
    void on(ReviewRequested event) {
        as(event.userId(), () -> reviews.open(event));
    }

    @ApplicationModuleListener
    void on(ReviewWithdrawn event) {
        as(event.userId(), () -> reviews.withdraw(event.kind(), event.subjectId(), event.userId()));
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

package com.heroweight.media.video;

import com.heroweight.identity.AccountPurged;
import com.heroweight.moderation.ReviewDecided;
import com.heroweight.moderation.ReviewRequested;
import com.heroweight.moderation.ReviewWithdrawn;
import com.heroweight.platform.LogKeys;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What happens to videos when other modules report something. A review that names a video keeps
 * the video until it is decided; the decision keeps it for good or starts the clock on it; a
 * review that goes away undecided lets go of it; a purged account takes its videos with it. Each of
 * these can be heard twice and gives the same result the second time.
 */
@Component
class MediaEvents {

    private static final Logger log = LoggerFactory.getLogger(MediaEvents.class);

    private final Videos videos;

    MediaEvents(Videos videos) {
        this.videos = videos;
    }

    @ApplicationModuleListener
    void on(ReviewRequested event) {
        if (event.videoId() != null) {
            as(event.userId(), () -> videos.handIn(event.videoId(), event.userId(), event.kind(), event.subjectId()));
        }
    }

    @ApplicationModuleListener
    void on(ReviewDecided event) {
        if (event.videoId() != null) {
            as(event.userId(), () -> videos.decide(event.videoId(), event.approved()));
        }
    }

    @ApplicationModuleListener
    void on(ReviewWithdrawn event) {
        as(event.userId(), () -> videos.takeBack(event.kind(), event.subjectId()));
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            videos.eraseAllOf(event.userId());
            log.info("media erased");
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

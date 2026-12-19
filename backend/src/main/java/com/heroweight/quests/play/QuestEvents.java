package com.heroweight.quests.play;

import com.heroweight.identity.AccountPurged;
import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.integrity.WorkoutReinstated;
import com.heroweight.integrity.WorkoutReviewed;
import com.heroweight.integrity.WorkoutRevoked;
import com.heroweight.moderation.ReviewDecided;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.platform.LogKeys;
import com.heroweight.training.WorkoutDeleted;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What quests do when other modules report something. A workout counts on integrity's word, never
 * for being finished: an assessed workout is taken in, one whose held XP a reviewer let through
 * starts counting, a deleted or revoked one stops, a reinstated one counts again. A reviewer's
 * decision about a video settles its skill quest, and a purged account is erased. Each of these
 * can be heard twice and gives the same result the second time. A deletion can also be heard
 * before the workout it deletes, which {@link Activities} copes with.
 */
@Component
class QuestEvents {

    private static final Logger log = LoggerFactory.getLogger(QuestEvents.class);

    private final Settlement settlement;
    private final Quests quests;

    QuestEvents(Settlement settlement, Quests quests) {
        this.settlement = settlement;
        this.quests = quests;
    }

    @ApplicationModuleListener
    void on(WorkoutAssessed event) {
        as(event.userId(), () -> settlement.assessed(event));
    }

    @ApplicationModuleListener
    void on(WorkoutReviewed event) {
        as(event.userId(), () -> settlement.reviewed(event.userId(), event.workoutId(), event.approved()));
    }

    @ApplicationModuleListener
    void on(WorkoutDeleted event) {
        as(event.userId(), () -> settlement.deleted(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(WorkoutRevoked event) {
        as(event.userId(), () -> settlement.revoked(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(WorkoutReinstated event) {
        as(event.userId(), () -> settlement.reinstated(event.userId(), event.workoutId()));
    }

    /** A reviewer decided about a video for a skill quest. Other kinds of review are somebody else's. */
    @ApplicationModuleListener
    void on(ReviewDecided event) {
        if (event.kind() == ReviewKind.QUEST_VIDEO) {
            as(event.userId(), () -> quests.decide(event.userId(), event.subjectId(), event.approved(), event.note()));
        }
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            settlement.eraseAllOf(event.userId());
            log.info("quest data erased");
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

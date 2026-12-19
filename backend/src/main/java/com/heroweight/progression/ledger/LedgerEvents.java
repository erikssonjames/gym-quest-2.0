package com.heroweight.progression.ledger;

import com.heroweight.identity.AccountPurged;
import com.heroweight.integrity.ReinstatementWithdrawn;
import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.integrity.WorkoutReinstated;
import com.heroweight.integrity.WorkoutReviewed;
import com.heroweight.integrity.WorkoutRevoked;
import com.heroweight.platform.LogKeys;
import com.heroweight.quests.RewardEarned;
import com.heroweight.quests.RewardKind;
import com.heroweight.quests.RewardWithdrawn;
import com.heroweight.training.WorkoutDeleted;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What happens to the ledger when other modules report something: an assessed workout is paid or
 * its XP held, a reviewed hold is released or turned down, a deleted workout is taken back, and so
 * is one a reviewer revoked, until it is reinstated; the reward of a quest or a badge is paid, and taken back if what earned it stops counting; a purged account is erased. A workout is paid on integrity's word, never for being finished. Each of these
 * can be heard twice and gives the same result the second time. They can also be heard out of order
 * (a workout deleted before it was paid), which {@link Ledger} copes with.
 */
@Component
class LedgerEvents {

    private static final Logger log = LoggerFactory.getLogger(LedgerEvents.class);

    private final Ledger ledger;

    LedgerEvents(Ledger ledger) {
        this.ledger = ledger;
    }

    @ApplicationModuleListener
    void on(WorkoutAssessed event) {
        as(event.userId(), () -> ledger.payWorkout(event));
    }

    @ApplicationModuleListener
    void on(WorkoutReviewed event) {
        as(event.userId(), () -> {
            if (event.approved()) {
                ledger.releaseWorkout(event.userId(), event.workoutId());
            } else {
                ledger.rejectWorkout(event.userId(), event.workoutId());
            }
        });
    }

    @ApplicationModuleListener
    void on(WorkoutDeleted event) {
        as(event.userId(), () -> ledger.reverseWorkout(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(ReinstatementWithdrawn event) {
        as(event.userId(), () -> ledger.reverseRestoration(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(WorkoutRevoked event) {
        as(event.userId(), () -> ledger.revokeWorkout(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(WorkoutReinstated event) {
        as(event.userId(), () -> ledger.reinstateWorkout(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(RewardEarned event) {
        as(
                event.userId(),
                () -> ledger.payReward(
                        sourceOf(event.kind()),
                        event.rewardId(),
                        event.userId(),
                        event.skill(),
                        event.xp(),
                        event.occurredAt()));
    }

    @ApplicationModuleListener
    void on(RewardWithdrawn event) {
        as(event.userId(), () -> ledger.withdrawReward(sourceOf(event.kind()), event.rewardId(), event.userId()));
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            ledger.eraseAllOf(event.userId());
            log.info("progression data erased");
        });
    }

    private static XpSource sourceOf(RewardKind kind) {
        return switch (kind) {
            case QUEST -> XpSource.QUEST;
            case BADGE -> XpSource.BADGE;
        };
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

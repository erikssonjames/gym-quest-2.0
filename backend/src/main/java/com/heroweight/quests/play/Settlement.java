package com.heroweight.quests.play;

import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.platform.IdLocks;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a change to a workout does to quests and badges. A workout that starts counting can take a
 * badge to its next tier, which pays at once; quests it finishes wait for the player to claim
 * them. A workout that stops counting takes back the claims and tiers that no longer hold without
 * it. Everything a player's workouts do to their quests happens one at a time.
 */
@Service
public class Settlement {

    private final Activities activities;
    private final Quests quests;
    private final Badges badges;
    private final IdLocks locks;

    Settlement(Activities activities, Quests quests, Badges badges, IdLocks locks) {
        this.activities = activities;
        this.quests = quests;
        this.badges = badges;
        this.locks = locks;
    }

    /** Integrity assessed a workout. It counts unless its XP is held or it came too late. */
    @Transactional
    public void assessed(WorkoutAssessed workout) {
        locks.lock(workout.userId());
        activities.record(workout).ifPresent(day -> gained(workout.userId()));
    }

    /** A reviewer decided about a workout whose XP was held. Let through, it counts from now on. */
    @Transactional
    public void reviewed(UUID userId, UUID workoutId, boolean approved) {
        locks.lock(userId);
        activities.review(userId, workoutId, approved).ifPresent(day -> gained(userId));
    }

    /** A reviewer took a workout's XP back. What it earned in quests and badges goes with it. */
    @Transactional
    public void revoked(UUID userId, UUID workoutId) {
        locks.lock(userId);
        activities.revoke(userId, workoutId).ifPresent(day -> lost(userId, day));
    }

    /** That sanction was lifted. The workout counts again; quests it finishes can be claimed anew. */
    @Transactional
    public void reinstated(UUID userId, UUID workoutId) {
        locks.lock(userId);
        activities.reinstate(userId, workoutId).ifPresent(day -> gained(userId));
    }

    /** The player deleted a workout. What it earned in quests and badges goes with it. */
    @Transactional
    public void deleted(UUID userId, UUID workoutId) {
        locks.lock(userId);
        activities.delete(userId, workoutId).ifPresent(day -> lost(userId, day));
    }

    /** Removes everything quests hold for a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        locks.lock(userId);
        quests.eraseAllOf(userId);
        badges.eraseAllOf(userId);
        activities.eraseAllOf(userId);
    }

    private void gained(UUID userId) {
        badges.award(userId, activities.counting(userId));
    }

    private void lost(UUID userId, LocalDate day) {
        List<Done> done = activities.counting(userId);
        quests.withdrawUnmet(userId, done, day);
        badges.withdrawUnmet(userId, done);
    }
}

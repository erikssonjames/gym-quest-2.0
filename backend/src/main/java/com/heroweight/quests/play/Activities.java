package com.heroweight.quests.play;

import com.heroweight.identity.UserDirectory;
import com.heroweight.integrity.AssessedSet;
import com.heroweight.integrity.WorkoutAssessed;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The workouts quests count from. Each method records what another module reported about a
 * workout, and answers with the day whose progress changed because of it, if any did. All of them
 * can be asked twice and do nothing the second time. A deletion can come before the workout
 * itself; a decision that comes before the workout it is about fails, and is handed in again.
 */
@Service
public class Activities {

    private static final Logger log = LoggerFactory.getLogger(Activities.class);

    private final ActivityRepository activities;
    private final UserDirectory users;
    private final Clock clock;

    Activities(ActivityRepository activities, UserDirectory users, Clock clock) {
        this.activities = activities;
        this.users = users;
        this.clock = clock;
    }

    /**
     * Takes in an assessed workout. It belongs to the day its end falls on in the player's own
     * time zone, as that is known now.
     *
     * @return the day that gained a workout, or empty when the workout does not count (yet)
     */
    @Transactional
    public Optional<LocalDate> record(WorkoutAssessed workout) {
        if (activities.existsById(workout.workoutId())) {
            // Heard before, or deleted before it could be heard.
            return Optional.empty();
        }
        LocalDate day = workout.occurredAt().atZone(users.timeZoneOf(workout.userId())).toLocalDate();
        Activity activity = activities.save(new Activity(
                workout.workoutId(),
                workout.userId(),
                workout.held() ? ActivityStatus.HELD : ActivityStatus.STANDING,
                workout.logging(),
                workout.occurredAt(),
                day,
                partsOf(workout.sets()),
                clock.instant()));
        log.atInfo()
                .addKeyValue("workoutId", workout.workoutId())
                .addKeyValue("day", day)
                .addKeyValue("counts", activity.counts())
                .log("workout taken in for quests");
        return activity.counts() ? Optional.of(day) : Optional.empty();
    }

    /** A reviewer decided about held XP. @return the day that gained a workout, if it now counts */
    @Transactional
    public Optional<LocalDate> review(UUID userId, UUID workoutId, boolean approved) {
        Activity activity = known(userId, workoutId);
        return activity.review(approved, clock.instant()) ? Optional.of(activity.getDay()) : Optional.empty();
    }

    /** A reviewer took the workout's XP back. @return the day that lost a workout, if it counted */
    @Transactional
    public Optional<LocalDate> revoke(UUID userId, UUID workoutId) {
        Activity activity = known(userId, workoutId);
        return activity.revoke(clock.instant()) ? Optional.of(activity.getDay()) : Optional.empty();
    }

    /** The sanction was lifted. @return the day that got its workout back, if it counts again */
    @Transactional
    public Optional<LocalDate> reinstate(UUID userId, UUID workoutId) {
        Activity activity = known(userId, workoutId);
        return activity.reinstate(clock.instant()) ? Optional.of(activity.getDay()) : Optional.empty();
    }

    /** The player deleted the workout. @return the day that lost a workout, if it counted */
    @Transactional
    public Optional<LocalDate> delete(UUID userId, UUID workoutId) {
        Optional<Activity> known = activities.findById(workoutId);
        if (known.isEmpty()) {
            // Deleted before it was assessed. The row keeps the assessment from counting it.
            activities.save(Activity.deletedUnseen(workoutId, userId, clock.instant()));
            return Optional.empty();
        }
        Activity activity = known.get();
        return activity.delete(clock.instant()) ? Optional.ofNullable(activity.getDay()) : Optional.empty();
    }

    /** The workouts of a player that count right now, the earliest first. */
    @Transactional(readOnly = true)
    public List<Done> counting(UUID userId) {
        return activities.findByUserIdAndDayIsNotNullOrderByDay(userId).stream()
                .filter(Activity::counts)
                .map(Activity::done)
                .toList();
    }

    @Transactional
    public void eraseAllOf(UUID userId) {
        activities.deleteByUserId(userId);
    }

    private Activity known(UUID userId, UUID workoutId) {
        return activities
                .findById(workoutId)
                .filter(activity -> activity.getUserId().equals(userId))
                // The decision overtook the workout it is about. Failing has the event handed in again.
                .orElseThrow(() -> new IllegalStateException("Workout %s is not known to quests yet.".formatted(workoutId)));
    }

    /** The sets of a workout added up per exercise, in the order the exercises first came up. */
    private static List<Done.Part> partsOf(List<AssessedSet> sets) {
        Map<UUID, Done.Part> byExercise = new LinkedHashMap<>();
        for (AssessedSet set : sets) {
            int reps = set.reps() == null ? 0 : set.reps();
            int seconds = set.durationSeconds() == null ? 0 : set.durationSeconds();
            byExercise.merge(
                    set.exerciseId(),
                    new Done.Part(set.exerciseId(), set.skill(), 1, reps, seconds),
                    (sum, next) -> new Done.Part(
                            sum.exerciseId(),
                            sum.skill(),
                            sum.sets() + 1,
                            sum.reps() + next.reps(),
                            sum.seconds() + next.seconds()));
        }
        return List.copyOf(byExercise.values());
    }
}

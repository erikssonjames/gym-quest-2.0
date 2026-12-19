package com.heroweight.progression.rules;

import com.heroweight.integrity.AssessedSet;
import com.heroweight.integrity.Logging;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Skill;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Works out what an assessed workout earns, per skill, before the day's limit. It only does
 * arithmetic on the rules it is given, so the service and the balancing simulator score a workout
 * in exactly the same way.
 */
public final class WorkoutScoring {

    private WorkoutScoring() {}

    /**
     * The XP of a workout's sets, added up per skill. Sets are taken in the order they were done:
     * which set of its exercise and of the workout a set is decides how much of its XP it keeps.
     * A skill that earned nothing is left out.
     *
     * @param logging how the logging of the workout counts, which every set of it shares
     */
    public static Map<Skill, Long> score(Rules.WorkoutXp rules, Logging logging, List<AssessedSet> sets) {
        double loggingShare = loggingShare(rules, logging);
        Map<Skill, Long> earned = new EnumMap<>(Skill.class);
        Map<UUID, Integer> setsOfExercise = new HashMap<>();
        int setsOfWorkout = 0;
        for (AssessedSet set : sets) {
            int nthOfExercise = setsOfExercise.merge(set.exerciseId(), 1, Integer::sum);
            int nthOfWorkout = ++setsOfWorkout;
            long xp = Math.round(rules.setXp()
                    * lengthShare(rules, set)
                    * effortShare(rules.effort(), set)
                    * tierShare(rules.setsPerExercise(), nthOfExercise)
                    * tierShare(rules.setsPerWorkout(), nthOfWorkout)
                    * loggingShare);
            if (xp > 0) {
                earned.merge(set.skill(), xp, Long::sum);
            }
        }
        return earned;
    }

    /** What a workout keeps for the way it was logged: all of it when logged live, nothing when too late. */
    private static double loggingShare(Rules.WorkoutXp rules, Logging logging) {
        return switch (logging) {
            case LIVE -> 1.0;
            case AFTERWARDS -> rules.afterwardsShare();
            case TOO_LATE -> 0.0;
        };
    }

    /** How much of its XP a set keeps for its length: all of it from the full number of reps or seconds. */
    private static double lengthShare(Rules.WorkoutXp rules, AssessedSet set) {
        Integer done = set.kind() == ExerciseKind.HOLD ? set.durationSeconds() : set.reps();
        int full = set.kind() == ExerciseKind.HOLD ? rules.fullSeconds() : rules.fullReps();
        if (done == null) {
            return rules.minShare();
        }
        return Math.clamp((double) done / full, rules.minShare(), 1.0);
    }

    /**
     * How much of its XP a set keeps for its weight next to the player's own baseline: all of it
     * from {@code fullFrom} of the baseline, less below. A set above the baseline earns no more
     * than one at it, so a bigger number never pays. A set without a baseline pays in full.
     */
    private static double effortShare(Rules.Effort rules, AssessedSet set) {
        if (set.relativeLoad() == null) {
            return 1.0;
        }
        return Math.clamp(set.relativeLoad() / rules.fullFrom(), rules.minShare(), 1.0);
    }

    /** The share the nth set (counting from 1) is paid: its tier's, or nothing beyond the last tier. */
    private static double tierShare(List<Rules.Tier> tiers, int nth) {
        int covered = 0;
        for (Rules.Tier tier : tiers) {
            covered += tier.sets();
            if (nth <= covered) {
                return tier.share();
            }
        }
        return 0;
    }
}

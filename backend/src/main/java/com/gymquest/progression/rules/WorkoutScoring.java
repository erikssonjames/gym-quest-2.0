package com.gymquest.progression.rules;

import com.gymquest.training.ExerciseKind;
import com.gymquest.training.LoggedSet;
import com.gymquest.training.Skill;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Works out what a finished workout pays, per skill. It only does arithmetic on the rules it is
 * given, so the service and the balancing simulator score a workout in exactly the same way.
 */
public final class WorkoutScoring {

    private WorkoutScoring() {}

    /**
     * The XP of a workout's sets, added up per skill. Sets are taken in the order they were done:
     * which set of its exercise and of the workout a set is decides how much of its XP it keeps.
     * A skill that earned nothing is left out.
     */
    public static Map<Skill, Long> score(Rules.WorkoutXp rules, List<LoggedSet> sets) {
        Map<Skill, Long> earned = new EnumMap<>(Skill.class);
        Map<UUID, Integer> setsOfExercise = new HashMap<>();
        int setsOfWorkout = 0;
        for (LoggedSet set : sets) {
            int nthOfExercise = setsOfExercise.merge(set.exerciseId(), 1, Integer::sum);
            int nthOfWorkout = ++setsOfWorkout;
            long xp = Math.round(rules.setXp()
                    * lengthShare(rules, set)
                    * tierShare(rules.setsPerExercise(), nthOfExercise)
                    * tierShare(rules.setsPerWorkout(), nthOfWorkout));
            if (xp > 0) {
                earned.merge(set.skill(), xp, Long::sum);
            }
        }
        return earned;
    }

    /** How much of its XP a set keeps for its length: all of it from the full number of reps or seconds. */
    private static double lengthShare(Rules.WorkoutXp rules, LoggedSet set) {
        Integer done = set.kind() == ExerciseKind.HOLD ? set.durationSeconds() : set.reps();
        int full = set.kind() == ExerciseKind.HOLD ? rules.fullSeconds() : rules.fullReps();
        if (done == null) {
            return rules.minShare();
        }
        return Math.clamp((double) done / full, rules.minShare(), 1.0);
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

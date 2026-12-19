package com.heroweight.progression.rules;

import java.util.List;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The numbers the game runs on: how much XP a workout pays, how much a day of workouts can pay, how
 * much XP a level costs, and where the ranks begin. They are data, one row of
 * {@code progression_rules} per version, and nothing in the code repeats them. A change is a new
 * version, added by a migration.
 *
 * @param overallCurve what the overall level costs, in XP from every source
 * @param skillCurve what a level in one skill costs, in XP earned in that skill
 * @param day the limit on what the workouts of one day pay together
 * @param ranks from the lowest level up; the first one starts at level 1
 */
public record Rules(Curve overallCurve, Curve skillCurve, WorkoutXp workout, Day day, List<Rank> ranks) {

    /** Strict on purpose: a misspelt name in the rules must fail, not quietly count as left out. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Reads rules as they are stored: one JSON document. */
    public static Rules fromJson(String json) {
        return JSON.readValue(json, Rules.class);
    }

    public Rules {
        ranks = List.copyOf(ranks);
        if (ranks.isEmpty() || ranks.getFirst().level() != 1) {
            throw new IllegalArgumentException("The first rank must start at level 1.");
        }
        for (int i = 1; i < ranks.size(); i++) {
            if (ranks.get(i).level() <= ranks.get(i - 1).level()) {
                throw new IllegalArgumentException("Ranks must be listed from the lowest level up.");
            }
        }
    }

    /**
     * The constants of the level curve, RuneScape's being 300, 7 and 4:
     *
     * <pre>xp(L) = floor( 1/divisor * sum(n = 1 .. L-1) floor(n + base * 2^(n / doublingLevels)) )</pre>
     *
     * @param base sets the cost of the first levels
     * @param doublingLevels after this many levels a level costs twice as much
     * @param divisor scales the whole curve down
     */
    public record Curve(double base, double doublingLevels, double divisor) {

        public Curve {
            if (base <= 0 || doublingLevels <= 0 || divisor <= 0) {
                throw new IllegalArgumentException("The constants of a level curve must be positive.");
            }
        }
    }

    /**
     * What the sets of one workout earn. A set is worth {@code setXp} when it is long enough, less
     * when it is short, less when it was far below what its player usually lifts, and less again
     * when it is one of very many: the first tier of {@code setsPerExercise} and
     * {@code setsPerWorkout} pays in full, later tiers a share, and sets beyond the last tier
     * nothing. A bigger number on the bar never pays more: XP follows the work done, not the number
     * typed in.
     *
     * @param fullReps a set of reps pays in full from this many reps
     * @param fullSeconds a hold pays in full from this many seconds
     * @param minShare the least a set can be worth for being short, as a share of {@code setXp}
     * @param afterwardsShare what a workout that was typed in afterwards, or received late, keeps of its XP
     */
    public record WorkoutXp(
            int setXp,
            int fullReps,
            int fullSeconds,
            double minShare,
            Effort effort,
            double afterwardsShare,
            List<Tier> setsPerExercise,
            List<Tier> setsPerWorkout) {

        public WorkoutXp {
            setsPerExercise = List.copyOf(setsPerExercise);
            setsPerWorkout = List.copyOf(setsPerWorkout);
            if (setXp <= 0 || fullReps <= 0 || fullSeconds <= 0 || minShare < 0 || minShare > 1) {
                throw new IllegalArgumentException("The XP of a set is not described by these numbers.");
            }
            if (effort == null || afterwardsShare < 0 || afterwardsShare > 1) {
                throw new IllegalArgumentException("What effort and late logging pay is not described by these numbers.");
            }
        }
    }

    /**
     * What a set keeps for its weight next to the player's own baseline for the exercise. The
     * baseline is the player's best of the last weeks; integrity works it out.
     *
     * @param fullFrom a set pays in full from this share of the baseline, and in proportion below it
     * @param minShare the least a set can be worth for being light
     */
    public record Effort(double fullFrom, double minShare) {

        public Effort {
            if (fullFrom <= 0 || fullFrom > 1 || minShare < 0 || minShare > 1) {
                throw new IllegalArgumentException("Effort is a share of the baseline and a least share, both up to 1.");
            }
        }
    }

    /**
     * The limit on what the workouts of one day pay together: the first {@code xp} they earn pays
     * the first tier's share, the next stretch the second tier's, and anything beyond the last tier
     * nothing. It covers workouts only. XP from other sources is not counted and not limited.
     */
    public record Day(List<XpTier> tiers) {

        public Day {
            tiers = List.copyOf(tiers);
            if (tiers.isEmpty()) {
                throw new IllegalArgumentException("A day needs at least one tier.");
            }
        }
    }

    /** The next {@code xp} XP of a day pay {@code share} of themselves. */
    public record XpTier(long xp, double share) {

        public XpTier {
            if (xp <= 0 || share < 0 || share > 1) {
                throw new IllegalArgumentException("A tier of the day is an amount of XP and a share between 0 and 1.");
            }
        }
    }

    /** The next {@code sets} sets pay {@code share} of their XP. */
    public record Tier(int sets, double share) {

        public Tier {
            if (sets <= 0 || share < 0 || share > 1) {
                throw new IllegalArgumentException("A tier is a number of sets and a share between 0 and 1.");
            }
        }
    }

    /**
     * A named stretch of overall levels.
     *
     * @param id a stable name for the app and the art to refer to; never changes once published
     * @param level the overall level the rank starts at
     */
    public record Rank(String id, String name, int level) {}

    /** The rank of a player at this overall level. */
    public Rank rankAt(int level) {
        Rank reached = ranks.getFirst();
        for (Rank rank : ranks) {
            if (rank.level() <= level) {
                reached = rank;
            }
        }
        return reached;
    }

    /** The rank after the one reached at this overall level, or null at the top. */
    public Rank rankAfter(int level) {
        return ranks.stream().filter(rank -> rank.level() > level).findFirst().orElse(null);
    }
}

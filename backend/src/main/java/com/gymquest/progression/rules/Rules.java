package com.gymquest.progression.rules;

import java.util.List;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * The numbers the game runs on: how much XP a workout pays, how much XP a level costs, and where
 * the ranks begin. They are data, one row of {@code progression_rules} per version, and nothing in
 * the code repeats them. A change is a new version, added by a migration.
 *
 * @param overallCurve what the overall level costs, in XP from every source
 * @param skillCurve what a level in one skill costs, in XP earned in that skill
 * @param ranks from the lowest level up; the first one starts at level 1
 */
public record Rules(Curve overallCurve, Curve skillCurve, WorkoutXp workout, List<Rank> ranks) {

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
     * What the sets of one workout pay. A set is worth {@code setXp} when it is long enough, less
     * when it is short, and less again when it is one of very many: the first tier of
     * {@code setsPerExercise} and {@code setsPerWorkout} pays in full, later tiers a share, and sets
     * beyond the last tier nothing. The weight on the bar does not count: XP follows the work done,
     * not the number typed in.
     *
     * @param fullReps a set of reps pays in full from this many reps
     * @param fullSeconds a hold pays in full from this many seconds
     * @param minShare the least a set can be worth for being short, as a share of {@code setXp}
     */
    public record WorkoutXp(
            int setXp, int fullReps, int fullSeconds, double minShare, List<Tier> setsPerExercise, List<Tier> setsPerWorkout) {

        public WorkoutXp {
            setsPerExercise = List.copyOf(setsPerExercise);
            setsPerWorkout = List.copyOf(setsPerWorkout);
            if (setXp <= 0 || fullReps <= 0 || fullSeconds <= 0 || minShare < 0 || minShare > 1) {
                throw new IllegalArgumentException("The XP of a set is not described by these numbers.");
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

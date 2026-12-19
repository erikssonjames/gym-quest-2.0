package com.heroweight.progression.rules;

import java.util.Arrays;

/**
 * Turns XP into a level and back. The curve is RuneScape's, with its three constants taken from the
 * rules: every level costs a little more than the one before, and the cost doubles every
 * {@code doublingLevels} levels. There is no last level; the table ends where the numbers no longer
 * fit, far beyond anything a player can earn.
 */
public final class LevelCurve {

    /** Where a player stands on the curve. */
    public record Standing(int level, long xpIntoLevel, long xpForLevel) {}

    /** More levels than any set of constants worth using can fill before the XP outgrows a long. */
    private static final int TABLE_SIZE = 10_000;

    /** {@code thresholds[i]} is the XP at which level {@code i + 1} begins. Level 1 begins at 0. */
    private final long[] thresholds;

    public LevelCurve(Rules.Curve curve) {
        long[] table = new long[TABLE_SIZE];
        int filled = 1;
        double sum = 0;
        for (int n = 1; n < TABLE_SIZE; n++) {
            // StrictMath, so every machine draws exactly the same curve.
            sum += Math.floor(n + curve.base() * StrictMath.pow(2, n / curve.doublingLevels()));
            double threshold = Math.floor(sum / curve.divisor());
            // Beyond 2^62 the XP of the level after would not fit in a long.
            if (threshold >= 0x1p62) {
                break;
            }
            table[n] = (long) threshold;
            if (table[n] <= table[n - 1]) {
                throw new IllegalArgumentException("Level %d would cost no XP with these constants.".formatted(n + 1));
            }
            filled = n + 1;
        }
        thresholds = Arrays.copyOf(table, filled);
    }

    /** The total XP at which this level is reached. Level 1 is reached with none. */
    public long xpFor(int level) {
        if (level < 1 || level > thresholds.length) {
            throw new IllegalArgumentException("There is no level " + level + ".");
        }
        return thresholds[level - 1];
    }

    public int levelAt(long xp) {
        int found = Arrays.binarySearch(thresholds, Math.max(0, xp));
        // An exact hit is the level that begins there; otherwise the level before the insertion point.
        return found >= 0 ? found + 1 : -found - 1;
    }

    /** The level this much XP amounts to, how far into it the player is, and how long the level is. */
    public Standing standing(long xp) {
        long total = Math.max(0, xp);
        int level = levelAt(total);
        long start = thresholds[level - 1];
        // The last level of the table has no end: it is shown as just begun.
        long end = level < thresholds.length ? thresholds[level] : Long.MAX_VALUE;
        return new Standing(level, total - start, end - start);
    }
}

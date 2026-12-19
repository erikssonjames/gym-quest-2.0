package com.heroweight.progression.rules;

/**
 * The limit on what the workouts of one day pay together. The XP a day's workouts earn is laid end
 * to end; the first stretch of it pays in full, later stretches a share, and what lies beyond the
 * last stretch nothing. So the total a day pays depends on how much was earned in it, not on how
 * that was split into workouts.
 */
public final class DayLimit {

    private DayLimit() {}

    /**
     * What a workout is paid for {@code earned} XP on a day whose workouts had already earned
     * {@code before}. Both are amounts before the limit.
     */
    public static long payable(Rules.Day rules, long before, long earned) {
        double paid = 0;
        long start = 0;
        for (Rules.XpTier tier : rules.tiers()) {
            long end = start + tier.xp();
            long from = Math.max(start, before);
            long to = Math.min(end, before + earned);
            if (to > from) {
                paid += (to - from) * tier.share();
            }
            start = end;
        }
        return Math.round(paid);
    }

    /** The most a day can pay, however much is earned in it. */
    public static long cap(Rules.Day rules) {
        return payable(rules, 0, Long.MAX_VALUE / 2);
    }
}

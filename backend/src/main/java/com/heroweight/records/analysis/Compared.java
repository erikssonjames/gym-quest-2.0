package com.heroweight.records.analysis;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * One number of a period next to the same number of another. A count is zero when nothing was done. A
 * best or an average is null then: nothing was measured, and that is not the same as zero.
 *
 * @param value null when the period has none
 * @param before null when the other period has none
 * @param percent the change as a share of what it was before. Null when one is missing or that is zero: nothing
 *     is a share of nothing
 */
public record Compared(Metric metric, BigDecimal value, BigDecimal before, BigDecimal percent) {

    public Compared(Metric metric, BigDecimal value, BigDecimal before) {
        this(metric, value, before, share(value, before));
    }

    static Compared count(Metric metric, long value, long before) {
        return new Compared(metric, BigDecimal.valueOf(value), BigDecimal.valueOf(before));
    }

    /** Two numbers that are told with fewer decimals than they have. The share is of what they really are. */
    public static Compared rounded(Metric metric, BigDecimal value, BigDecimal before, int decimals) {
        return new Compared(
                metric,
                value.setScale(decimals, RoundingMode.HALF_UP),
                before.setScale(decimals, RoundingMode.HALF_UP),
                share(value, before));
    }

    /** Null when one of the two is missing. */
    public BigDecimal change() {
        return value == null || before == null ? null : value.subtract(before);
    }

    private static BigDecimal share(BigDecimal value, BigDecimal before) {
        if (value == null || before == null || before.signum() == 0) {
            return null;
        }
        return value.subtract(before).multiply(BigDecimal.valueOf(100)).divide(before, 1, RoundingMode.HALF_UP);
    }
}

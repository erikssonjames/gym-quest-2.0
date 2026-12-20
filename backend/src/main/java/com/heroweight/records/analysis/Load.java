package com.heroweight.records.analysis;

import com.heroweight.training.FinishedWorkouts.DoneSet;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/** The weight that was moved: kilograms times reps, and how many reps it took. */
public record Load(BigDecimal volumeKg, long reps) {

    static final Load NONE = new Load(BigDecimal.ZERO, 0);

    /** Of all of these sets. One without weight adds nothing. */
    public static Load of(Collection<DoneSet> sets) {
        return sets.stream()
                .filter(Load::weighted)
                .map(set -> new Load(set.weightKg().multiply(BigDecimal.valueOf(set.reps())), set.reps()))
                .reduce(NONE, Load::plus);
    }

    /**
     * Of the working sets of one exercise in one session: those of at least so many percent of its
     * heaviest. The rest are warm-ups, which would pull an average down the more of them are logged.
     */
    public static Load ofWorkingSets(Collection<DoneSet> session, int percentOfHeaviest) {
        BigDecimal heaviest = session.stream()
                .filter(Load::weighted)
                .map(DoneSet::weightKg)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        BigDecimal least = heaviest.multiply(BigDecimal.valueOf(percentOfHeaviest)).movePointLeft(2);
        return of(session.stream()
                .filter(Load::weighted)
                .filter(set -> set.weightKg().compareTo(least) >= 0)
                .toList());
    }

    public Load plus(Load other) {
        return new Load(volumeKg.add(other.volumeKg), reps + other.reps);
    }

    /** The weight of an average rep. Null when there was none with weight. */
    public BigDecimal averageKg() {
        return reps == 0 ? null : volumeKg.divide(BigDecimal.valueOf(reps), 1, RoundingMode.HALF_UP);
    }

    private static boolean weighted(DoneSet set) {
        return set.weightKg() != null && set.weightKg().signum() > 0 && set.reps() != null && set.reps() > 0;
    }
}

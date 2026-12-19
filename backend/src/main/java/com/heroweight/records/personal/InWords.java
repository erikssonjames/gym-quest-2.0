package com.heroweight.records.personal;

import com.heroweight.records.Measure;
import java.math.BigDecimal;

/** Sets and what they are ranked by, as sentences are made of them. */
public final class InWords {

    private InWords() {}

    /** What a measure ranks by, in words: {@code 140 kg}, {@code 32 reps}, {@code 95 seconds}. */
    public static String amount(Measure measure, BigDecimal value) {
        return switch (measure) {
            case WEIGHT, ONE_REP_MAX -> kg(value);
            case REPS -> counted(value.intValue(), "rep");
            case SECONDS -> counted(value.intValue(), "second");
        };
    }

    /** A set in words, with everything that was logged of it. */
    public static String logged(Mark mark) {
        return switch (mark.measure()) {
            case WEIGHT, ONE_REP_MAX -> "%s for %s".formatted(kg(mark.weightKg()), counted(mark.reps(), "rep"));
            case REPS -> counted(mark.reps(), "rep") + added(mark.weightKg());
            case SECONDS -> counted(mark.seconds(), "second") + added(mark.weightKg());
        };
    }

    /**
     * A record a workout set, as one sentence: {@code Bench Press: 65 kg for 5 reps, up from 60 kg}.
     * An estimate says that it is one.
     */
    public static String broken(PersonalRecords.Broken broken) {
        Mark mark = broken.mark();
        String set = mark.measure() == Measure.ONE_REP_MAX
                ? "an estimated %s for one rep".formatted(kg(mark.value()))
                : mark.measure() == Measure.WEIGHT && mark.kind() != com.heroweight.training.ExerciseKind.WEIGHTS
                        ? "%s added for %s".formatted(kg(mark.weightKg()), counted(mark.reps(), "rep"))
                        : logged(mark);
        return "%s: %s, up from %s".formatted(mark.exerciseName(), set, amount(mark.measure(), broken.previous()));
    }

    private static String added(BigDecimal weightKg) {
        return weightKg == null ? "" : " with %s added".formatted(kg(weightKg));
    }

    private static String kg(BigDecimal weight) {
        return weight.stripTrailingZeros().toPlainString() + " kg";
    }

    private static String counted(int count, String unit) {
        return count == 1 ? "1 " + unit : "%d %ss".formatted(count, unit);
    }
}

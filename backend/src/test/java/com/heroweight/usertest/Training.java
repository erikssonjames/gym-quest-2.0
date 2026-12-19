package com.heroweight.usertest;

import com.heroweight.usertest.Stage.SetOf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The sessions prepared players do: three ordinary ones, and the sets to build others from. */
final class Training {

    private Training() {}

    /** A session and what it is called in the history. */
    record Session(String name, List<SetOf> sets) {}

    static List<SetOf> lift(String exercise, int sets, int reps, double weightKg) {
        return Collections.nCopies(sets, new SetOf(exercise, reps, weightKg, null));
    }

    static List<SetOf> reps(String exercise, int sets, int reps) {
        return Collections.nCopies(sets, new SetOf(exercise, reps, null, null));
    }

    static List<SetOf> hold(String exercise, int sets, int seconds) {
        return Collections.nCopies(sets, new SetOf(exercise, null, null, seconds));
    }

    @SafeVarargs
    static List<SetOf> of(List<SetOf>... exercises) {
        List<SetOf> all = new ArrayList<>();
        for (List<SetOf> sets : exercises) {
            all.addAll(sets);
        }
        return all;
    }

    /**
     * The nth session of somebody who trains push, pull and legs in turn and adds a little weight
     * as the weeks go by.
     *
     * @param strength 1 for somebody who benches 60 kg for eight reps when they begin
     */
    static Session ordinary(int nth, double strength) {
        double stronger = strength * (1 + 0.004 * nth);
        return switch (nth % 3) {
            case 0 ->
                new Session(
                        "Push day",
                        of(
                                lift("bench-press", 4, 8, plates(60 * stronger)),
                                lift("overhead-press", 3, 8, plates(37.5 * stronger)),
                                reps("dip", 3, 10),
                                lift("triceps-pushdown", 3, 12, plates(25 * stronger))));
            case 1 ->
                new Session(
                        "Pull day",
                        of(
                                lift("deadlift", 3, 6, plates(100 * stronger)),
                                lift("barbell-row", 4, 8, plates(55 * stronger)),
                                reps("pull-up", 3, 8),
                                lift("barbell-curl", 3, 10, plates(25 * stronger))));
            default ->
                new Session(
                        "Leg day",
                        of(
                                lift("back-squat", 4, 8, plates(80 * stronger)),
                                lift("romanian-deadlift", 3, 8, plates(70 * stronger)),
                                lift("leg-press", 3, 10, plates(140 * stronger)),
                                hold("plank", 3, 60)));
        };
    }

    /** The nearest weight that plates of 1.25 kg make. */
    private static double plates(double weightKg) {
        return Math.round(weightKg / 2.5) * 2.5;
    }
}

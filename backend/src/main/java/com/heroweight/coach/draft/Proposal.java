package com.heroweight.coach.draft;

import java.util.List;
import java.util.UUID;

/** A workout the AI built, checked: everything in it can be saved as a plan. */
public record Proposal(String name, String why, List<Line> exercises) {

    /** One exercise with its target: reps, or seconds when it is held. The other one is null. */
    public record Line(UUID exerciseId, int targetSets, Integer targetReps, Integer targetSeconds) {}
}

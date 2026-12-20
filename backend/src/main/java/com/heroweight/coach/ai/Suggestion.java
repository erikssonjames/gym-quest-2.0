package com.heroweight.coach.ai;

import java.util.List;

/**
 * A workout as the AI put it, before anything in it has been checked.
 *
 * @param why a sentence or two on why it looks the way it does
 * @param lines the exercises in the order they are done
 */
public record Suggestion(String name, String why, List<Line> lines) {

    /** @param amount reps in a set, or seconds for an exercise that is held */
    public record Line(String slug, int sets, int amount) {}
}

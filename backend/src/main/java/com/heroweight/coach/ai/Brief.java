package com.heroweight.coach.ai;

import com.heroweight.training.Exercises;
import java.util.List;

/**
 * Everything the AI is told. It leaves our server, so what is not in here is as deliberate as what
 * is: no name, no id of a person, no weights and no body weight ({@code docs/decisions/0048}).
 *
 * @param wish the player's own words, or null
 * @param choices the exercises the workout may be put together from
 * @param recent what the player trained lately, by the exercise's slug
 * @param change the proposal the player wants changed, or null for a new workout
 */
public record Brief(
        Goal goal,
        int minutes,
        String wish,
        List<Exercises.Choice> choices,
        List<Trained> recent,
        Suggestion change) {

    public record Trained(String slug, int sets) {}
}

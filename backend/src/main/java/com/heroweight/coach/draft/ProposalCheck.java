package com.heroweight.coach.draft;

import com.heroweight.coach.ai.Suggestion;
import com.heroweight.platform.Wording;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Exercises;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Makes a proposal of what the AI suggested. An AI can name an exercise there is not, or a hundred
 * sets: what is not among the choices is left out, and every number is brought within what the
 * plan editor allows.
 */
final class ProposalCheck {

    /** More than fits in a workout; a plan may hold thirty. */
    private static final int MOST_EXERCISES = 15;

    private static final int LONGEST_NAME = 60;
    private static final int LONGEST_WHY = 500;
    private static final String PLAIN_NAME = "Workout from AI";

    private ProposalCheck() {}

    /** The proposal, or nothing when no exercise is left. */
    static Optional<Proposal> check(Suggestion suggestion, List<Exercises.Choice> choices) {
        Map<String, Exercises.Choice> bySlug =
                choices.stream().collect(Collectors.toMap(Exercises.Choice::slug, Function.identity()));
        Set<UUID> used = new HashSet<>();
        List<Proposal.Line> lines = suggestion.lines().stream()
                .filter(line -> bySlug.containsKey(line.slug()))
                .filter(line -> used.add(bySlug.get(line.slug()).id()))
                .limit(MOST_EXERCISES)
                .map(line -> target(bySlug.get(line.slug()), line))
                .toList();
        if (lines.isEmpty()) {
            return Optional.empty();
        }
        String why = suggestion.why() == null ? "" : suggestion.why().strip();
        return Optional.of(new Proposal(
                name(suggestion.name()), Wording.isRefused(why) ? "" : cut(why, LONGEST_WHY), lines));
    }

    private static Proposal.Line target(Exercises.Choice exercise, Suggestion.Line line) {
        int sets = Math.clamp(line.sets(), 1, 20);
        return exercise.kind() == ExerciseKind.HOLD
                ? new Proposal.Line(exercise.id(), sets, null, Math.clamp(line.amount(), 5, 600))
                : new Proposal.Line(exercise.id(), sets, Math.clamp(line.amount(), 1, 100), null);
    }

    /** A shared workout carries its plan's name to other players, so a name has to be fit to read. */
    private static String name(String suggested) {
        String name = suggested == null ? "" : cut(suggested.strip(), LONGEST_NAME);
        return name.isBlank() || Wording.isRefused(name) ? PLAIN_NAME : name;
    }

    private static String cut(String text, int longest) {
        return text.length() <= longest ? text : text.substring(0, longest - 1).strip() + "…";
    }
}

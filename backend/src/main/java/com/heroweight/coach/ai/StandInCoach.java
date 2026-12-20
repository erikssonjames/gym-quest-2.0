package com.heroweight.coach.ai;

import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Exercises;
import com.heroweight.training.MuscleGroup;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Plays the AI on a developer's machine, as Mailpit plays the mail server, so that the screens can be
 * walked through without a key. It takes one exercise for each part of the body, and says that it
 * is not the real thing. A wish with "no answer" or "decline" in it fails that way.
 */
class StandInCoach implements Coach {

    /** Long enough to see the app wait. */
    private static final Duration THINKING = Duration.ofSeconds(3);

    private static final int MINUTES_PER_EXERCISE = 9;

    @Override
    public Answer suggest(Brief brief) {
        try {
            Thread.sleep(THINKING);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CoachFailure(CoachFailure.Reason.NO_ANSWER, false, "interrupted", e);
        }
        String wish = brief.wish() == null ? "" : brief.wish().toLowerCase();
        if (wish.contains("no answer")) {
            throw new CoachFailure(CoachFailure.Reason.NO_ANSWER, false, "asked to fail", null);
        }
        if (wish.contains("decline")) {
            throw new CoachFailure(CoachFailure.Reason.DECLINED, false, "asked to decline", null);
        }

        int wanted = Math.clamp(brief.minutes() / MINUTES_PER_EXERCISE, 2, MuscleGroup.values().length);
        Set<MuscleGroup> covered = EnumSet.noneOf(MuscleGroup.class);
        List<Suggestion.Line> lines = new ArrayList<>();
        for (Exercises.Choice choice : brief.choices()) {
            if (lines.size() < wanted && covered.add(choice.muscleGroup())) {
                lines.add(new Suggestion.Line(choice.slug(), 3, choice.kind() == ExerciseKind.HOLD ? 30 : 10));
            }
        }
        String name = brief.change() == null ? "Stand-in workout" : "Changed workout";
        String why = "Made by the stand-in for the AI, which takes one exercise for each part of the body. "
                + "With a key for Claude this says why the workout looks the way it does.";
        return new Answer(new Suggestion(name, why, lines), "stand-in", 0, 0);
    }
}

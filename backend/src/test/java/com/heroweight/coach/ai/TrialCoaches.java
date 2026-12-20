package com.heroweight.coach.ai;

import com.heroweight.coach.config.CoachProperties;
import java.time.Duration;

/** Claude as the service asks it, for the trial of the coach ({@code coach.draft.CoachTrial}). */
public final class TrialCoaches {

    private TrialCoaches() {}

    /** The settings of application.yaml, with the model and the effort the trial is comparing. */
    public static Coach claude(String apiKey, String model, String effort) {
        return new ClaudeCoach(new CoachProperties.Claude(
                apiKey, "https://api.anthropic.com", model, effort, 8000, Duration.ofSeconds(90)));
    }

    /** What the service sends, in words, so the report can say how long a request is. */
    public static String describe(Brief brief) {
        return ClaudeCoach.describe(brief);
    }
}

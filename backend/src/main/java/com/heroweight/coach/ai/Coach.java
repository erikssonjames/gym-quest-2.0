package com.heroweight.coach.ai;

/** The AI that puts a workout together. */
public interface Coach {

    /** Whether there is an AI to ask. */
    default boolean enabled() {
        return true;
    }

    /**
     * Asks for a workout. Takes as long as the AI does, often half a minute, so never call it on a
     * request's thread or inside a transaction.
     *
     * @throws CoachFailure when there is no answer to use
     */
    Answer suggest(Brief brief);

    /**
     * @param model which model answered
     * @param inputTokens what was read and {@code outputTokens} what was written: what it cost
     */
    record Answer(Suggestion suggestion, String model, long inputTokens, long outputTokens) {}
}

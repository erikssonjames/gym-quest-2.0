package com.heroweight.coach.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code heroweight.coach}. The values and what they mean are in application.yaml.
 *
 * @param claude how Claude is asked
 * @param standIn answer with a made-up workout instead of asking Claude; for developer machines
 * @param freeDrafts how many workouts anybody can have built, ever
 * @param plusDrafts how many somebody with Plus can have built within {@code memberWindow}
 * @param maxDrafts the same for Plus Max
 * @param startsPerDay how many one account can ask for in a day, the failed ones included
 * @param dailyCeiling how many all accounts together can ask for in a day
 * @param recentTraining how far back the AI is told what was trained
 * @param textRetention how long a request and its proposal are kept
 * @param giveUpAfter when a draft still being built is taken to be lost
 */
@ConfigurationProperties(prefix = "heroweight.coach")
public record CoachProperties(
        Claude claude,
        boolean standIn,
        int freeDrafts,
        int plusDrafts,
        int maxDrafts,
        Duration memberWindow,
        int startsPerDay,
        int dailyCeiling,
        Duration recentTraining,
        Duration textRetention,
        Duration giveUpAfter) {

    /**
     * @param apiKey the key of the Claude API, or blank, and then nothing can be built
     * @param effort how much the model thinks first: low, medium, high
     * @param maxTokens the longest answer, what the model thinks included
     */
    public record Claude(
            String apiKey, String baseUrl, String model, String effort, int maxTokens, Duration timeout) {}
}

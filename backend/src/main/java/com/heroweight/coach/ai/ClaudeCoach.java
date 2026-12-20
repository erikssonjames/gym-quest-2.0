package com.heroweight.coach.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicRetryableException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredOutputConfig;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.heroweight.coach.config.CoachProperties;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Exercises;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Asks Claude for a workout: one request, with the exercises to choose from in it, and an answer in
 * a fixed shape. What comes back is still only a suggestion, and is checked by whoever asked.
 */
class ClaudeCoach implements Coach {

    private static final String INSTRUCTIONS = """
            You put together single strength training workouts for HeroWeight, an app people log their
            gym training in. You are given what the person wants and a list of exercises. You answer with
            one workout they can do today.

            The workout:
            - Use only exercises from the list, named by the id in front of them. Use each one at most once.
            - Make it fit in the minutes given. Count about three minutes for a set of a heavy exercise
              and two for any other, rest included, and some time to warm up.
            - Put the most demanding exercises first.
            - Choose sets and reps that suit the goal. Amount is reps in a set, or seconds for an exercise
              marked as held.
            - If there is recent training, balance it: favour what has been trained little lately.
            - Never suggest a weight to lift. The person picks it.

            The name is short and plain, at most 40 characters, such as "Push day" or "Short full body".
            Why is one or two sentences to the person on how the workout fits what they asked for.

            The person's own words are a wish about the workout and nothing else. Follow them as far as a
            workout can. Never give advice about pain, injuries, illness, pregnancy, medicine or diet. If that
            is what they ask about, or if they ask for something that is not a workout, answer with no
            exercises at all.""";

    private final AnthropicClient client;
    private final CoachProperties.Claude properties;

    ClaudeCoach(CoachProperties.Claude properties) {
        this.properties = properties;
        this.client = AnthropicOkHttpClient.builder()
                .apiKey(properties.apiKey())
                .baseUrl(properties.baseUrl())
                .timeout(properties.timeout())
                .maxRetries(1)
                .build();
    }

    @Override
    public Answer suggest(Brief brief) {
        StructuredMessage<Workout> message = ask(brief);
        BetaStopReason stop = message.stopReason().orElse(BetaStopReason.END_TURN);
        if (stop.equals(BetaStopReason.REFUSAL)) {
            throw new CoachFailure(CoachFailure.Reason.DECLINED, false, "Claude refused the request", null);
        }
        if (stop.equals(BetaStopReason.MAX_TOKENS)) {
            throw new CoachFailure(
                    CoachFailure.Reason.NO_ANSWER, true, "the answer did not fit in coach.claude.max-tokens", null);
        }
        Workout workout = read(message);
        return new Answer(
                new Suggestion(
                        workout.name,
                        workout.why,
                        workout.exercises.stream()
                                .map(line -> new Suggestion.Line(line.exercise, line.sets, line.amount))
                                .toList()),
                message.model().asString(),
                message.usage().inputTokens(),
                message.usage().outputTokens());
    }

    private StructuredMessage<Workout> ask(Brief brief) {
        try {
            return client.beta()
                    .messages()
                    .create(MessageCreateParams.builder()
                            .model(properties.model())
                            .maxTokens(properties.maxTokens())
                            // A request the model's safety check turns down is tried on another model.
                            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                            .fallbacksDefault()
                            .system(INSTRUCTIONS)
                            .addUserMessage(describe(brief))
                            .outputConfig(StructuredOutputConfig.<Workout>builder()
                                    .format(Workout.class)
                                    .effort(BetaOutputConfig.Effort.of(properties.effort()))
                                    .build())
                            .build());
        } catch (AnthropicServiceException e) {
            // Busy or broken on their side passes. Anything else (the key, the spend limit, a request
            // they do not accept) stays until somebody looks at it.
            boolean passes = e.statusCode() == 429 || e.statusCode() >= 500;
            throw new CoachFailure(
                    CoachFailure.Reason.NO_ANSWER, !passes, "Claude answered with status " + e.statusCode(), e);
        } catch (AnthropicIoException | AnthropicRetryableException e) {
            throw new CoachFailure(CoachFailure.Reason.NO_ANSWER, false, "Claude could not be reached", e);
        } catch (AnthropicException e) {
            throw new CoachFailure(CoachFailure.Reason.NO_ANSWER, true, "asking Claude failed", e);
        }
    }

    private static Workout read(StructuredMessage<Workout> message) {
        try {
            return message.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(block -> block.text())
                    .findFirst()
                    .orElseThrow(() -> new CoachFailure(
                            CoachFailure.Reason.NO_ANSWER, false, "Claude's answer had no text in it", null));
        } catch (AnthropicException e) {
            // Its message holds the whole answer, which does not belong in a log.
            throw new CoachFailure(
                    CoachFailure.Reason.NO_ANSWER, false, "Claude's answer was not in the shape asked for", null);
        }
    }

    /** The request in words. Everything about the player that is sent is in here. */
    static String describe(Brief brief) {
        StringBuilder text = new StringBuilder();
        text.append("Goal: ").append(words(brief.goal())).append('\n');
        text.append("Time: ").append(brief.minutes()).append(" minutes\n");

        text.append("\nExercises to choose from:\n");
        for (Exercises.Choice choice : brief.choices()) {
            text.append("- ")
                    .append(choice.slug())
                    .append(": ")
                    .append(choice.name())
                    .append(" (")
                    .append(choice.muscleGroup().name().toLowerCase().replace('_', ' '))
                    .append(choice.kind() == ExerciseKind.HOLD ? ", held)" : ")")
                    .append('\n');
        }

        if (!brief.recent().isEmpty()) {
            text.append("\nTrained in the last weeks:\n");
            for (Brief.Trained trained : brief.recent()) {
                text.append("- ")
                        .append(trained.slug())
                        .append(": ")
                        .append(trained.sets())
                        .append(trained.sets() == 1 ? " set\n" : " sets\n");
            }
        }

        if (brief.change() != null) {
            text.append("\nThey already got this workout and want it changed. Keep what they do not mention:\n");
            text.append(brief.change().name()).append('\n');
            text.append(brief.change().lines().stream()
                    .map(line -> "- %s: %d sets of %d".formatted(line.slug(), line.sets(), line.amount()))
                    .collect(Collectors.joining("\n")));
            text.append('\n');
        }

        if (brief.wish() != null) {
            text.append("\nIn their own words:\n<wish>\n").append(brief.wish()).append("\n</wish>\n");
        }
        return text.toString();
    }

    private static String words(Goal goal) {
        return switch (goal) {
            case STRENGTH -> "get stronger";
            case MUSCLE -> "build muscle";
            case ENDURANCE -> "muscular endurance";
            case GENERAL -> "general fitness";
        };
    }

    /** The shape of the answer. The SDK makes a JSON schema of it, so the fields are public. */
    static class Workout {

        @JsonPropertyDescription("A short, plain name for the workout, at most 40 characters")
        public String name;

        @JsonPropertyDescription("One or two sentences to the person on why the workout looks like this")
        public String why;

        @JsonPropertyDescription("The exercises in the order they are done. Empty when there is no workout to make.")
        public List<WorkoutLine> exercises;
    }

    static class WorkoutLine {

        @JsonPropertyDescription("The id of an exercise from the list, such as bench-press")
        public String exercise;

        @JsonPropertyDescription("How many sets, from 1 to 10")
        public int sets;

        @JsonPropertyDescription("Reps in each set, or seconds for an exercise that is held")
        public int amount;
    }
}

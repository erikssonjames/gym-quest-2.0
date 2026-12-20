package com.heroweight.coach.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.heroweight.coach.config.CoachProperties;
import com.heroweight.training.Equipment;
import com.heroweight.training.ExerciseKind;
import com.heroweight.training.Exercises;
import com.heroweight.training.MuscleGroup;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What goes over the wire to Claude, and what is made of its answers. A local server plays its API. */
class ClaudeCoachTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final Exercises.Choice BENCH = new Exercises.Choice(
            UUID.randomUUID(),
            "bench-press",
            "Bench press",
            ExerciseKind.WEIGHTS,
            MuscleGroup.CHEST,
            Equipment.BARBELL);
    private static final Exercises.Choice PLANK = new Exercises.Choice(
            UUID.randomUUID(), "plank", "Plank", ExerciseKind.HOLD, MuscleGroup.CORE, Equipment.NONE);

    private HttpServer server;
    private final AtomicInteger requests = new AtomicInteger();
    private volatile JsonNode request;
    private volatile Map<String, List<String>> headers;
    private volatile int status = 200;
    private volatile String answer = "";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/v1/messages", exchange -> {
            requests.incrementAndGet();
            headers = exchange.getRequestHeaders();
            request = JSON.readTree(exchange.getRequestBody().readAllBytes());
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void asksOnceWithTheChoicesAndReadsTheWorkout() {
        answer = message("end_turn", """
                {"name": "Push day", "why": "Short and heavy.",
                 "exercises": [{"exercise": "bench-press", "sets": 4, "amount": 6},
                               {"exercise": "plank", "sets": 3, "amount": 45}]}""");

        Coach.Answer answered = coach().suggest(brief("no jumping", null));

        assertThat(answered.suggestion())
                .isEqualTo(new Suggestion(
                        "Push day",
                        "Short and heavy.",
                        List.of(new Suggestion.Line("bench-press", 4, 6), new Suggestion.Line("plank", 3, 45))));
        assertThat(answered.model()).isEqualTo("claude-opus-5-5");
        assertThat(answered.inputTokens()).isEqualTo(1500);
        assertThat(answered.outputTokens()).isEqualTo(300);

        assertThat(requests).hasValue(1);
        assertThat(request.get("model").asString()).isEqualTo("claude-opus-5-5");
        assertThat(request.get("output_config").get("effort").asString()).isEqualTo("low");
        assertThat(request.get("output_config").get("format").get("type").asString()).isEqualTo("json_schema");
        assertThat(request.get("fallbacks").asString()).isEqualTo("default");
        // Nothing that says who asks: the request has no metadata at all.
        assertThat(request.propertyNames())
                .containsExactlyInAnyOrder(
                        "model", "max_tokens", "system", "messages", "output_config", "fallbacks");
        assertThat(headers).containsEntry("Authorization", List.of("Bearer test-key"));
        assertThat(String.join(",", headers.get("Anthropic-beta"))).contains("server-side-fallback");
    }

    @Test
    void whatIsSentAboutThePlayerIsTheRequestAndWhatTheyTrained() {
        Suggestion earlier =
                new Suggestion("Push day", "Because.", List.of(new Suggestion.Line("bench-press", 4, 8)));

        assertThat(ClaudeCoach.describe(brief("no jumping", earlier))).isEqualTo("""
                Goal: get stronger
                Time: 45 minutes

                Exercises to choose from:
                - bench-press: Bench press (chest)
                - plank: Plank (core, held)

                Trained in the last weeks:
                - bench-press: 12 sets
                - plank: 1 set

                They already got this workout and want it changed. Keep what they do not mention:
                Push day
                - bench-press: 4 sets of 8

                In their own words:
                <wish>
                no jumping
                </wish>
                """);
        assertThat(ClaudeCoach.describe(brief(null, null))).doesNotContain("own words", "already got");
    }

    @Test
    void aRefusalIsToldApartFromNoAnswer() {
        answer = message("refusal", "");
        CoachFailure refused = failure();
        assertThat(refused.reason()).isEqualTo(CoachFailure.Reason.DECLINED);
        assertThat(refused.needsLook()).isFalse();

        answer = message("max_tokens", "{\"name\": \"Pu");
        CoachFailure cutOff = failure();
        assertThat(cutOff.reason()).isEqualTo(CoachFailure.Reason.NO_ANSWER);
        assertThat(cutOff.needsLook()).isTrue();

        answer = message("end_turn", "I would rather not answer in JSON");
        CoachFailure garbled = failure();
        assertThat(garbled.reason()).isEqualTo(CoachFailure.Reason.NO_ANSWER);
        assertThat(garbled.getMessage()).doesNotContain("rather");
    }

    @Test
    void aBusyClaudeIsAskedOnceMoreAndABadKeyIsForAPersonToFix() {
        answer = """
                {"type": "error", "error": {"type": "overloaded_error", "message": "Overloaded"}}""";
        status = 529;
        assertThat(failure().needsLook()).isFalse();
        assertThat(requests).hasValue(2);

        requests.set(0);
        answer = """
                {"type": "error", "error": {"type": "authentication_error", "message": "invalid x-api-key"}}""";
        status = 401;
        CoachFailure unauthorized = failure();
        assertThat(unauthorized.reason()).isEqualTo(CoachFailure.Reason.NO_ANSWER);
        assertThat(unauthorized.needsLook()).isTrue();
        assertThat(requests).hasValue(1);

        server.stop(0);
        assertThat(failure().needsLook()).isFalse();
    }

    private CoachFailure failure() {
        return catchThrowableOfType(CoachFailure.class, () -> coach().suggest(brief(null, null)));
    }

    private ClaudeCoach coach() {
        return new ClaudeCoach(new CoachProperties.Claude(
                "test-key",
                "http://localhost:" + server.getAddress().getPort(),
                "claude-opus-5-5",
                "low",
                8000,
                Duration.ofSeconds(10)));
    }

    private static Brief brief(String wish, Suggestion change) {
        return new Brief(
                Goal.STRENGTH,
                45,
                wish,
                List.of(BENCH, PLANK),
                List.of(new Brief.Trained("bench-press", 12), new Brief.Trained("plank", 1)),
                change);
    }

    private static String message(String stopReason, String text) {
        return JSON.writeValueAsString(Map.of(
                "id", "msg_test",
                "type", "message",
                "role", "assistant",
                "model", "claude-opus-5-5",
                "content", text.isEmpty() ? List.of() : List.of(Map.of("type", "text", "text", text)),
                "stop_reason", stopReason,
                "usage", Map.of("input_tokens", 1500, "output_tokens", 300)));
    }
}

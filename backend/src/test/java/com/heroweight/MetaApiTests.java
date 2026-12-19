package com.heroweight;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ApiIntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class MetaApiTests {

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Value("${local.server.port}")
    int port;

    @Test
    void metaReportsTheBuildAndTheMinimumAppVersion() throws Exception {
        HttpResponse<String> response = get("/api/v1/meta");

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = json.readTree(response.body());
        assertThat(body.get("version").asString()).matches("\\d+\\.\\d+\\.\\d+.*");
        assertThat(body.get("commit").asString()).isNotBlank();
        assertThat(body.get("minAppVersion").asString()).matches("\\d+\\.\\d+\\.\\d+");
    }

    @Test
    void logLinesCarryTheIdsTheClientSent(CapturedOutput output) throws Exception {
        HttpResponse<String> response = get(
                "/api/v1/meta",
                "X-Request-Id", "it-request-1",
                "X-Client-Session-Id", "it-client-session-1",
                "X-App-Version", "9.9.9",
                "X-Platform", "android");

        assertThat(response.headers().firstValue("X-Request-Id")).contains("it-request-1");
        String line = awaitLogLine(output, "\"requestId\":\"it-request-1\"");
        assertThat(line)
                .contains("request completed")
                .contains("\"clientSessionId\":\"it-client-session-1\"")
                .contains("\"appVersion\":\"9.9.9\"")
                .contains("\"platform\":\"android\"")
                .contains("\"path\":\"/api/v1/meta\"")
                .contains("\"status\":200");
    }

    @Test
    void anUnusableRequestIdIsReplaced() throws Exception {
        HttpResponse<String> response = get("/api/v1/meta", "X-Request-Id", "not a valid id {\"x\":1}");

        assertThat(response.headers().firstValue("X-Request-Id"))
                .hasValueSatisfying(id -> assertThat(id).matches("[0-9a-f-]{36}"));
    }

    @Test
    void errorsAreProblemDocumentsWithTheRequestId() throws Exception {
        // Under /api/v1/auth, which needs no token; anywhere else the answer would be 401 before 404.
        HttpResponse<String> response = get("/api/v1/auth/does-not-exist", "X-Request-Id", "it-request-404");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).startsWith("application/problem+json"));
        JsonNode body = json.readTree(response.body());
        assertThat(body.get("status").asInt()).isEqualTo(404);
        assertThat(body.get("requestId").asString()).isEqualTo("it-request-404");
    }

    @Test
    void healthIsUpWithTheDatabaseConnected() throws Exception {
        HttpResponse<String> response = get("/actuator/health/readiness");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json.readTree(response.body()).get("status").asString()).isEqualTo("UP");
    }

    private HttpResponse<String> get(String path, String... headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (headers.length > 0) {
            request.headers(headers);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** The completion line is written just after the response is sent, so give it a moment. */
    private static String awaitLogLine(CapturedOutput output, String marker) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (Instant.now().isBefore(deadline)) {
            for (String line : output.getOut().split("\\R")) {
                if (line.contains(marker)) {
                    return line;
                }
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no log line containing " + marker);
    }
}

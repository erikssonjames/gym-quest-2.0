package com.gymquest.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Calls the running service over HTTP, the way the app does, and hands back status and JSON body. */
public final class TestApi {

    public record Reply(int status, JsonNode body, HttpHeaders headers) {

        /** The {@code code} of a problem document, or null. */
        public String code() {
            return body != null && body.has("code") ? body.get("code").asString() : null;
        }

        public String text(String field) {
            return body.get(field).asString();
        }
    }

    /** What a successful sign-in hands the app. */
    public record SignedIn(String accessToken, String refreshToken, String userId, JsonNode body) {

        public static SignedIn from(Reply reply) {
            if (reply.status() != 200) {
                throw new AssertionError("sign-in failed: " + reply.status() + " " + reply.body());
            }
            return new SignedIn(
                    reply.text("accessToken"),
                    reply.text("refreshToken"),
                    reply.body().get("user").get("id").asString(),
                    reply.body());
        }
    }

    public static final String PASSWORD = "correct horse battery";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient http = HttpClient.newHttpClient();
    private final String baseUrl;

    public TestApi(int port) {
        this.baseUrl = "http://localhost:" + port;
    }

    /** An address no other test uses, so tests can share one database. */
    public static String newEmail() {
        return "lifter-" + UUID.randomUUID().toString().substring(0, 13) + "@example.com";
    }

    /** Signs up with {@link #PASSWORD}. */
    public SignedIn register(String email) {
        return SignedIn.from(post("/api/v1/auth/register", Map.of("email", email, "password", PASSWORD), null));
    }

    public SignedIn login(String email, String password) {
        return SignedIn.from(post("/api/v1/auth/login", Map.of("email", email, "password", password), null));
    }

    public Reply refresh(String refreshToken) {
        return post("/api/v1/auth/refresh", Map.of("refreshToken", refreshToken), null);
    }

    public Reply get(String path, String accessToken, String... headers) {
        return send("GET", path, null, accessToken, headers);
    }

    public Reply post(String path, Map<String, ?> body, String accessToken, String... headers) {
        return send("POST", path, body, accessToken, headers);
    }

    public Reply put(String path, Map<String, ?> body, String accessToken) {
        return send("PUT", path, body, accessToken);
    }

    public Reply patch(String path, Map<String, ?> body, String accessToken) {
        return send("PATCH", path, body, accessToken);
    }

    public Reply delete(String path, String accessToken) {
        return send("DELETE", path, null, accessToken);
    }

    private Reply send(String method, String path, Map<String, ?> body, String accessToken, String... headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path));
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json");
            request.method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        }
        if (accessToken != null) {
            request.header("Authorization", "Bearer " + accessToken);
        }
        if (headers.length > 0) {
            request.headers(headers);
        }
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            JsonNode json = response.body().isBlank() ? null : JSON.readTree(response.body());
            return new Reply(response.statusCode(), json, response.headers());
        } catch (IOException e) {
            throw new AssertionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}

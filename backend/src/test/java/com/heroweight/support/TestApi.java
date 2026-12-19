package com.heroweight.support;

import com.heroweight.platform.LegalDocuments;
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

    /** The date of birth of every player a test signs up: somebody old enough. */
    public static final String BIRTH_DATE = "1990-05-17";

    /** The terms in force, which a sign-up has to name. */
    public static final String TERMS = LegalDocuments.TERMS_VERSION;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient http = HttpClient.newHttpClient();
    private final String baseUrl;
    private final RecordingMailer mailer;

    /** @param mailer where the service's emails end up; sign-up reads its code from there */
    public TestApi(int port, RecordingMailer mailer) {
        this.baseUrl = "http://localhost:" + port;
        this.mailer = mailer;
    }

    /** An address no other test uses, so tests can share one database. */
    public static String newEmail() {
        return "lifter-" + UUID.randomUUID().toString().substring(0, 13) + "@example.com";
    }

    /** Signs up with {@link #PASSWORD}: asks for the code, reads it from the email, and finishes with it. */
    public SignedIn register(String email) {
        Reply asked = requestSignUp(email);
        if (asked.status() != 202) {
            throw new AssertionError("sign-up refused: " + asked.status() + " " + asked.body());
        }
        return SignedIn.from(confirmSignUp(email, mailer.awaitCode(email, "sign-up code"), PASSWORD));
    }

    /** The first step of signing up, by somebody old enough: asks for the code. */
    public Reply requestSignUp(String email) {
        return post("/api/v1/auth/sign-up", Map.of("email", email, "birthDate", BIRTH_DATE), null);
    }

    public Reply confirmSignUp(String email, String code, String password) {
        return post(
                "/api/v1/auth/sign-up/confirm",
                Map.of(
                        "email", email,
                        "code", code,
                        "password", password,
                        "birthDate", BIRTH_DATE,
                        "termsVersion", TERMS),
                null);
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

    /** Sends a file as it is, the way the app sends a picture. */
    public Reply putFile(String path, byte[] file, String contentType, String accessToken) {
        return send(
                HttpRequest.newBuilder(URI.create(baseUrl + path))
                        .header("Content-Type", contentType)
                        .PUT(HttpRequest.BodyPublishers.ofByteArray(file)),
                accessToken);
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
        if (headers.length > 0) {
            request.headers(headers);
        }
        return send(request, accessToken);
    }

    private Reply send(HttpRequest.Builder request, String accessToken) {
        if (accessToken != null) {
            request.header("Authorization", "Bearer " + accessToken);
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

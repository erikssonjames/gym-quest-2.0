package com.heroweight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * api/openapi.json is the contract the mobile client is generated from.
 * This test keeps it in step with the code: it fails when they differ,
 * and rewrites the file when run with -PupdateOpenApi.
 */
@ApiIntegrationTest
class OpenApiSnapshotTests {

    private final JsonMapper json = JsonMapper.builder().build();

    @Value("${local.server.port}")
    int port;

    @Test
    void theCommittedContractMatchesTheCode() throws Exception {
        String location = System.getProperty("openapi.snapshot");
        assumeTrue(location != null, "run through Gradle to check the contract");
        Path snapshot = Path.of(location);

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(
                        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/v3/api-docs"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode current = json.readTree(response.body());

        if (Boolean.getBoolean("openapi.update")) {
            String pretty = json.writerWithDefaultPrettyPrinter().writeValueAsString(current);
            Files.createDirectories(snapshot.getParent());
            Files.writeString(snapshot, pretty.replace("\r\n", "\n") + "\n");
            return;
        }

        assertThat(snapshot)
                .as("api/openapi.json is missing; run ./gradlew test -PupdateOpenApi")
                .exists();
        assertThat(current)
                .as("api/openapi.json is out of date; run ./gradlew test -PupdateOpenApi, "
                        + "then pnpm api:generate in mobile/")
                .isEqualTo(json.readTree(Files.readString(snapshot)));
    }
}

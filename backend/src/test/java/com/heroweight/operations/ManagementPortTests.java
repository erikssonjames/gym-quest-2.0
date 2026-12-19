package com.heroweight.operations;

import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.TestcontainersConfiguration;
import com.heroweight.support.TestSupportConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * The service as production runs it: health and metrics on a port of their own. That port is not
 * routed from outside, so the metrics are given out there without a token, and nowhere else.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
@ActiveProfiles("test")
@Import({TestcontainersConfiguration.class, TestSupportConfiguration.class})
class ManagementPortTests {

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;

    @Value("${local.management.port}")
    int managementPort;

    @Test
    void metricsAndHealthAreOnTheManagementPortAndNotOnTheApis() throws Exception {
        assertThat(managementPort).isNotEqualTo(port);

        HttpResponse<String> metrics = get(managementPort, "/actuator/prometheus");
        assertThat(metrics.statusCode()).isEqualTo(200);
        assertThat(metrics.body()).contains("jvm_memory_used_bytes{").contains("heroweight_events_unhandled{");
        assertThat(get(managementPort, "/actuator/health/readiness").statusCode()).isEqualTo(200);
        assertThat(get(managementPort, "/actuator/health/liveness").statusCode()).isEqualTo(200);

        // What the world reaches has none of it, and the API is not served on the other port.
        assertThat(get(port, "/actuator/prometheus").statusCode()).isIn(401, 404);
        assertThat(get(port, "/actuator/health").statusCode()).isIn(401, 404);
        assertThat(get(port, "/api/v1/meta").statusCode()).isEqualTo(200);
        assertThat(get(managementPort, "/api/v1/meta").statusCode()).isIn(401, 404);
    }

    private HttpResponse<String> get(int onPort, String path) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + onPort + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}

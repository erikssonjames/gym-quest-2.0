package com.heroweight.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.coach.config.CoachProperties;
import com.heroweight.identity.config.IdentityProperties;
import com.heroweight.media.config.MediaProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The pages people read without an account. Besides being there, they have to say what the
 * service does: a number that is a setting is compared with the setting, so that changing one
 * without the other fails here.
 */
@ApiIntegrationTest
class LegalPagesTests {

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;

    @Autowired
    HeroWeightProperties properties;

    @Autowired
    IdentityProperties identity;

    @Autowired
    MediaProperties media;

    @Autowired
    CoachProperties coach;

    @Test
    void everyPageIsServedToSomebodyWithoutAnAccount() throws Exception {
        for (String page : new String[] {"", "/privacy", "/terms", "/delete-account", "/support"}) {
            HttpResponse<String> response = get("/legal" + page);

            assertThat(response.statusCode()).as(page).isEqualTo(200);
            assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("text/html");
            assertThat(response.body()).contains("<h1>").doesNotContain("{{");
        }
        assertThat(get("/legal/nothing").statusCode()).isEqualTo(404);
    }

    @Test
    void thePagesNameTheVersionsTheAppIsTold() throws Exception {
        JsonNode meta = JsonMapper.builder().build().readTree(get("/api/v1/meta").body());

        assertThat(meta.get("termsVersion").asString()).isEqualTo(LegalDocuments.TERMS_VERSION);
        assertThat(meta.get("privacyVersion").asString()).isEqualTo(LegalDocuments.PRIVACY_VERSION);
        assertThat(meta.get("minimumAge").asInt()).isEqualTo(16);
        assertThat(meta.get("contactEmail").asString()).isEqualTo(properties.legal().contactEmail());
        assertThat(get("/legal/terms").body()).contains("Version " + LegalDocuments.TERMS_VERSION);
        assertThat(get("/legal/privacy").body()).contains("Version " + LegalDocuments.PRIVACY_VERSION);
    }

    @Test
    void thePolicySaysWhatTheSettingsSay() throws Exception {
        String privacy = get("/legal/privacy").body();
        String terms = get("/legal/terms").body();
        String deletion = get("/legal/delete-account").body();
        String age = properties.legal().minimumAge() + " or older";

        assertThat(privacy).contains(age).contains("mailto:" + properties.legal().contactEmail());
        assertThat(terms).contains(age);

        // How long a deleted account waits, in words, because the pages say "thirty days".
        assertThat(identity.accountDeletionGrace().toDays()).isEqualTo(30);
        assertThat(privacy).contains("Thirty days later everything is erased");
        assertThat(deletion).contains("thirty days later");

        assertThat(privacy)
                .contains("turned down after " + media.rejectedRetention().toDays() + " days")
                .contains("removed after a day")
                .contains("its entry is removed after " + identity.sessionRetention().toDays() + " days")
                .contains("signed out after " + identity.refreshTokenTtl().toDays() + " days");
        assertThat(media.unusedRetention().toHours()).isEqualTo(24);

        // What the AI is told, and how long it is kept here.
        assertThat(coach.recentTraining().toDays()).isEqualTo(28);
        assertThat(privacy)
                .contains("in the last four weeks")
                .contains("what it answered:</strong> " + coach.textRetention().toDays() + " days");
    }

    @Test
    void thePagesAreNotPartOfTheApiDocument() throws Exception {
        JsonNode paths = JsonMapper.builder().build().readTree(get("/v3/api-docs").body()).get("paths");

        assertThat(paths.propertyNames()).isNotEmpty().allMatch(path -> path.startsWith("/api/v1/"));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}

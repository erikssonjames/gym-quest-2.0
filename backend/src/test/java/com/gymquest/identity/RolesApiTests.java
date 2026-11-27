package com.gymquest.identity;

import static com.gymquest.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.gymquest.ApiIntegrationTest;
import com.gymquest.support.RecordingMailer;
import com.gymquest.support.TestApi;
import com.gymquest.support.TestApi.Reply;
import com.gymquest.support.TestApi.SignedIn;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import tools.jackson.databind.JsonNode;

/** The admin role: where the first admin comes from, and what it guards. */
@ApiIntegrationTest
class RolesApiTests {

    // Named in the test profile's gymquest.identity.admin-emails.
    private static final String ADMIN_EMAIL = "boss@example.com";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Test
    void theConfiguredAdminGetsTheRoleOnceTheirEmailIsVerifiedAndCanGrantItToOthers() {
        TestApi api = new TestApi(port);
        SignedIn boss = api.register(ADMIN_EMAIL);
        SignedIn player = api.register(newEmail());
        String rolesOfPlayer = "/api/v1/admin/users/" + player.userId() + "/roles";
        Map<String, Object> makeAdmin = Map.of("roles", List.of("ADMIN"));

        // Anyone can sign up with that address; the role waits for proof that it is theirs.
        assertThat(boss.body().get("user").get("roles")).isEmpty();
        Reply refused = api.put(rolesOfPlayer, makeAdmin, boss.accessToken());
        assertThat(refused.status()).isEqualTo(403);
        assertThat(refused.code()).isEqualTo("forbidden");
        assertThat(refused.text("requestId")).isNotBlank();
        assertThat(api.put(rolesOfPlayer, makeAdmin, null).status()).isEqualTo(401);

        api.post(
                "/api/v1/me/email-verification/confirm",
                Map.of("code", mailer.awaitCode(ADMIN_EMAIL, "Confirm your email")),
                boss.accessToken());
        Reply bossAsAdmin = api.refresh(boss.refreshToken());
        assertThat(bossAsAdmin.body().get("user").get("roles"))
                .extracting(JsonNode::asString)
                .containsExactly("ADMIN");
        String adminToken = bossAsAdmin.text("accessToken");

        assertThat(api.put(rolesOfPlayer, makeAdmin, adminToken).status()).isEqualTo(204);
        // The player's current token still says "no roles"; the next one carries the new role.
        assertThat(api.put(rolesOfPlayer, makeAdmin, player.accessToken()).status()).isEqualTo(403);
        Reply playerAsAdmin = api.refresh(player.refreshToken());
        assertThat(api.put(rolesOfPlayer, makeAdmin, playerAsAdmin.text("accessToken")).status())
                .isEqualTo(204);

        Reply selfDemotion = api.put(
                "/api/v1/admin/users/" + boss.userId() + "/roles", Map.of("roles", List.of()), adminToken);
        assertThat(selfDemotion.status()).isEqualTo(409);
        assertThat(selfDemotion.code()).isEqualTo("cannot_demote_self");

        Reply unknownUser = api.put(
                "/api/v1/admin/users/00000000-0000-7000-8000-000000000000/roles", makeAdmin, adminToken);
        assertThat(unknownUser.status()).isEqualTo(404);
    }
}

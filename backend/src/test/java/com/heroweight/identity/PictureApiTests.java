package com.heroweight.identity;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.function.BooleanSupplier;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/** What a player is shown by: a drawn avatar they choose, or a picture of their own. */
@ApiIntegrationTest
class PictureApiTests {

    // Named in the test profile's heroweight.identity.admin-emails.
    private static final String REVIEWER_EMAIL = "reviewer@example.com";

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();

    TestApi api;
    SignedIn player;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
    }

    @Test
    void aPlayerIsShownByTheAvatarTheyChose() {
        JsonNode atFirst = api.get("/api/v1/me", player.accessToken()).body().get("face");
        assertThat(atFirst.has("avatar")).isFalse();
        assertThat(atFirst.has("pictureId")).isFalse();

        Reply chosen = api.patch("/api/v1/me", Map.of("avatar", "fox"), player.accessToken());
        assertThat(chosen.status()).isEqualTo(200);
        assertThat(chosen.body().get("face").get("avatar").asString()).isEqualTo("fox");
        // Another change leaves it alone.
        assertThat(api.patch("/api/v1/me", Map.of("displayName", "Sam"), player.accessToken())
                        .body()
                        .get("face")
                        .get("avatar")
                        .asString())
                .isEqualTo("fox");
        // Others see it, on the player's page.
        SignedIn other = api.register(newEmail());
        assertThat(api.get("/api/v1/players/" + player.userId(), other.accessToken())
                        .body()
                        .get("face")
                        .get("avatar")
                        .asString())
                .isEqualTo("fox");

        Reply malformed = api.patch("/api/v1/me", Map.of("avatar", "../../etc"), player.accessToken());
        assertThat(malformed.status()).isEqualTo(400);
        assertThat(malformed.body().get("errors").get(0).get("field").asString()).isEqualTo("avatar");
    }

    @Test
    void aPictureIsKeptAsASmallSquareAndReadWithoutAToken() throws IOException {
        // Three stripes across: the middle one is what the square is taken from.
        Reply set = setPicture(player, image("jpeg", 1800, 600), "image/jpeg");

        assertThat(set.status()).isEqualTo(200);
        String first = set.body().get("face").get("pictureId").asString();
        HttpResponse<byte[]> read = read(first);
        assertThat(read.statusCode()).isEqualTo(200);
        assertThat(read.headers().firstValue("Content-Type")).hasValue("image/jpeg");
        assertThat(read.headers().firstValue("Cache-Control")).hasValue("max-age=86400, private");
        BufferedImage kept = ImageIO.read(new ByteArrayInputStream(read.body()));
        assertThat(kept.getWidth()).isEqualTo(512);
        assertThat(kept.getHeight()).isEqualTo(512);
        for (int x : new int[] {20, 256, 490}) {
            Color middle = new Color(kept.getRGB(x, 256));
            assertThat(middle.getGreen()).isGreaterThan(180);
            assertThat(middle.getRed()).isLessThan(80);
        }

        // A new picture is a new address, and the old one is gone.
        String second = setPicture(player, image("png", 300, 400), "image/png")
                .body()
                .get("face")
                .get("pictureId")
                .asString();
        assertThat(second).isNotEqualTo(first);
        assertThat(read(first).statusCode()).isEqualTo(404);
        assertThat(read(second).statusCode()).isEqualTo(200);

        // Choosing an avatar takes the picture down, and so does asking for that.
        Reply avatar = api.patch("/api/v1/me", Map.of("avatar", "bear"), player.accessToken());
        assertThat(avatar.body().get("face").has("pictureId")).isFalse();
        assertThat(read(second).statusCode()).isEqualTo(404);
        String third = setPicture(player, image("jpeg", 600, 600), "image/jpeg")
                .body()
                .get("face")
                .get("pictureId")
                .asString();
        Reply removed = api.delete("/api/v1/me/picture", player.accessToken());
        assertThat(removed.status()).isEqualTo(200);
        assertThat(removed.body().get("face").has("pictureId")).isFalse();
        assertThat(removed.body().get("face").get("avatar").asString()).isEqualTo("bear");
        assertThat(read(third).statusCode()).isEqualTo(404);
        assertThat(api.delete("/api/v1/me/picture", player.accessToken()).status()).isEqualTo(200);
    }

    @Test
    void whatIsNotAPictureIsRefused() throws IOException {
        assertThat(setPicture(player, "<svg onload=alert(1)>".getBytes(), "image/png").code())
                .isEqualTo("picture_unreadable");
        byte[] cutShort = new byte[40];
        System.arraycopy(image("png", 300, 300), 0, cutShort, 0, cutShort.length);
        assertThat(setPicture(player, cutShort, "image/png").code()).isEqualTo("picture_unreadable");
        assertThat(setPicture(player, new byte[0], "image/jpeg").status()).isEqualTo(400);
        assertThat(setPicture(player, image("jpeg", 300, 300), "image/gif").status()).isEqualTo(415);
        Reply tooLarge = setPicture(player, new byte[10 * 1024 * 1024 + 1], "image/jpeg");
        assertThat(tooLarge.status()).isEqualTo(413);
        assertThat(tooLarge.code()).isEqualTo("picture_too_large");
        assertThat(api.get("/api/v1/me", player.accessToken()).body().get("face").has("pictureId"))
                .isFalse();
    }

    @Test
    void aReviewerTakesAPictureDownAndThePlayerIsTold() throws IOException {
        SignedIn reviewer = reviewer();
        String picture = setPicture(player, image("jpeg", 600, 600), "image/jpeg")
                .body()
                .get("face")
                .get("pictureId")
                .asString();
        String path = "/api/v1/admin/users/" + player.userId() + "/picture";

        assertThat(api.delete(path, player.accessToken()).status()).isEqualTo(403);
        assertThat(api.delete(path, reviewer.accessToken()).status()).isEqualTo(204);
        assertThat(api.delete(path, reviewer.accessToken()).status()).isEqualTo(204);
        assertThat(api.delete("/api/v1/admin/users/" + Ids.newId() + "/picture", reviewer.accessToken()).status())
                .isEqualTo(404);

        assertThat(read(picture).statusCode()).isEqualTo(404);
        await(() -> !api.get("/api/v1/notifications", player.accessToken())
                .body()
                .get("notifications")
                .isEmpty());
        JsonNode told = api.get("/api/v1/notifications", player.accessToken()).body().get("notifications");
        assertThat(told).hasSize(1);
        assertThat(told.get(0).get("text").asString()).contains("took your profile picture down");
    }

    @Test
    void aPictureIsInTheExportAndGoesWithTheAccount() throws IOException {
        setPicture(player, image("jpeg", 600, 600), "image/jpeg");

        JsonNode exported = api.get("/api/v1/me/export", player.accessToken())
                .body()
                .get("data")
                .get("profilePicture");
        assertThat(exported).hasSize(1);
        assertThat(exported.get(0).has("image")).isFalse();
        byte[] jpeg = java.util.Base64.getDecoder().decode(exported.get(0).get("jpegBase64").asString());
        assertThat(ImageIO.read(new ByteArrayInputStream(jpeg)).getWidth()).isEqualTo(512);

        jdbc.update("delete from app_user where id = ?::uuid", player.userId());
        assertThat(jdbc.queryForObject(
                        "select count(*) from profile_picture where user_id = ?::uuid", Integer.class, player.userId()))
                .isZero();
    }

    /** A picture in three stripes from left to right: red, green, blue. */
    private static byte[] image(String format, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = image.createGraphics();
        Color[] stripes = {Color.RED, Color.GREEN, Color.BLUE};
        for (int i = 0; i < stripes.length; i++) {
            canvas.setColor(stripes[i]);
            canvas.fillRect(i * width / 3, 0, width / 3 + 1, height);
        }
        canvas.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, format, bytes)).isTrue();
        return bytes.toByteArray();
    }

    private Reply setPicture(SignedIn user, byte[] file, String contentType) {
        return api.putFile("/api/v1/me/picture", file, contentType, user.accessToken());
    }

    /** Reads a picture the way an image on a screen does. */
    private HttpResponse<byte[]> read(String pictureId) {
        try {
            return http.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/pictures/" + pictureId))
                            .build(),
                    HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new AssertionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private SignedIn reviewer() {
        try {
            return api.login(REVIEWER_EMAIL, TestApi.PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(REVIEWER_EMAIL);
        }
    }

    private static void await(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(8));
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("still not true after 8 seconds");
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }
}

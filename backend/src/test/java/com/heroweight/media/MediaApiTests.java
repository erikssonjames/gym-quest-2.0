package com.heroweight.media;

import static com.heroweight.support.TestApi.newEmail;
import static org.assertj.core.api.Assertions.assertThat;

import com.heroweight.ApiIntegrationTest;
import com.heroweight.identity.account.AccountPurger;
import com.heroweight.media.config.MediaProperties;
import com.heroweight.media.video.VideoChecks;
import com.heroweight.media.video.Videos;
import com.heroweight.moderation.ReviewKind;
import com.heroweight.moderation.ReviewRequested;
import com.heroweight.moderation.ReviewWithdrawn;
import com.heroweight.platform.Ids;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.ScriptedVideoInspector;
import com.heroweight.support.TestApi;
import com.heroweight.support.TestApi.Reply;
import com.heroweight.support.TestApi.SignedIn;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/**
 * Videos from the outside: a file is uploaded in parts to addresses the API hands out, checked,
 * and played from another such address; a review that names it keeps it, and what nobody makes
 * anything of is removed. The object store is an S3Mock in Docker, and a test video is a file that
 * says what the check is to find in it (see {@link ScriptedVideoInspector}).
 */
@ApiIntegrationTest
class MediaApiTests {

    // Named in the test profile's heroweight.identity.admin-emails.
    private static final String REVIEWER_EMAIL = "reviewer@example.com";

    /** The part size of the test profile. */
    private static final int PART = 5 * 1024 * 1024;

    @Value("${local.server.port}")
    int port;

    @Autowired
    RecordingMailer mailer;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    AccountPurger purger;

    @Autowired
    Videos videos;

    @Autowired
    VideoChecks checks;

    @Autowired
    MediaProperties properties;

    @Autowired
    ApplicationEventPublisher publisher;

    @Autowired
    PlatformTransactionManager transactions;

    final HttpClient http = HttpClient.newHttpClient();

    TestApi api;
    SignedIn player;

    @BeforeEach
    void setUp() {
        api = new TestApi(port, mailer);
        player = api.register(newEmail());
    }

    @Test
    void aVideoIsUploadedInPartsCheckedAndPlayed() {
        byte[] file = video(12, PART + 1000);
        String id = Ids.newId().toString();
        String path = "/api/v1/media/videos/" + id;
        Map<String, Object> start = Map.of("source", "CAMERA", "contentType", "video/mp4", "sizeBytes", file.length);

        Reply started = api.put(path, start, player.accessToken());
        assertThat(started.status()).isEqualTo(200);
        assertThat(started.body().get("partSize").asInt()).isEqualTo(PART);
        assertThat(started.body().get("video").get("status").asString()).isEqualTo("UPLOADING");
        assertThat(started.body().get("video").get("source").asString()).isEqualTo("CAMERA");
        assertThat(started.body().get("parts")).extracting(part -> part.get("number").asInt()).containsExactly(1, 2);
        String firstPart = started.body().get("parts").get(0).get("url").asString();
        // R2 refuses a part whose address asks for a checksum the phone does not send.
        assertThat(firstPart).doesNotContain("x-amz-checksum").doesNotContain("x-amz-sdk-checksum-algorithm");

        // The connection is lost after the first part. Asking again says where to go on.
        assertThat(put(firstPart, Arrays.copyOfRange(file, 0, PART))).isEqualTo(200);
        Reply early = api.post(path + "/completion", null, player.accessToken());
        assertThat(early.status()).isEqualTo(409);
        assertThat(early.code()).isEqualTo("upload_incomplete");
        Reply resumed = api.put(path, start, player.accessToken());
        assertThat(resumed.body().get("parts")).extracting(part -> part.get("number").asInt()).containsExactly(2);
        assertThat(put(resumed.body().get("parts").get(0).get("url").asString(), Arrays.copyOfRange(file, PART, file.length)))
                .isEqualTo(200);

        Reply finished = api.post(path + "/completion", null, player.accessToken());
        assertThat(finished.status()).isEqualTo(200);
        assertThat(finished.text("status")).isIn("UPLOADED", "CHECKING", "READY");

        // The check follows by itself.
        await(() -> status(id).equals("READY"));
        JsonNode ready = api.get(path, player.accessToken()).body();
        assertThat(ready.get("durationMs").asInt()).isEqualTo(12_000);
        assertThat(ready.get("width").asInt()).isEqualTo(1080);
        assertThat(ready.get("height").asInt()).isEqualTo(1920);
        assertThat(ready.get("sizeBytes").asLong()).isEqualTo(file.length);
        assertThat(ready.get("recordedAt").asString()).isEqualTo("2026-11-01T10:00:00Z");
        assertThat(ready.get("underReview").asBoolean()).isFalse();
        assertThat(ready.has("problem")).isFalse();

        // It plays from the store, whole or from the middle, without the API's token.
        HttpResponse<byte[]> whole = get(ready.get("playbackUrl").asString());
        assertThat(whole.statusCode()).isEqualTo(200);
        assertThat(whole.body()).isEqualTo(file);
        HttpResponse<byte[]> middle = get(ready.get("playbackUrl").asString(), "Range", "bytes=8-14");
        assertThat(middle.statusCode()).isEqualTo(206);
        assertThat(new String(middle.body(), StandardCharsets.ISO_8859_1)).isEqualTo("seconds");
        assertThat(new String(get(ready.get("posterUrl").asString()).body(), StandardCharsets.ISO_8859_1))
                .startsWith("a poster of GQVIDEO seconds=12");

        // Saying it all again changes nothing.
        assertThat(api.post(path + "/completion", null, player.accessToken()).text("status")).isEqualTo("READY");
        assertThat(api.put(path, start, player.accessToken()).body().get("parts")).isEmpty();

        // A video is its owner's, and a reviewer's to watch.
        SignedIn other = api.register(newEmail());
        Reply forOther = api.get(path, other.accessToken());
        assertThat(forOther.status()).isEqualTo(404);
        assertThat(forOther.code()).isEqualTo("video_not_found");
        assertThat(api.put(path, start, other.accessToken()).code()).isEqualTo("video_not_found");
        assertThat(api.delete(path, other.accessToken()).status()).isEqualTo(404);
        assertThat(api.get(path, null).status()).isEqualTo(401);
        assertThat(api.get(path, reviewer().accessToken()).body().has("playbackUrl")).isTrue();

        // Its owner can remove it, and then the file is gone too.
        assertThat(api.delete(path, player.accessToken()).status()).isEqualTo(204);
        assertThat(api.get(path, player.accessToken()).status()).isEqualTo(404);
        assertThat(get(ready.get("playbackUrl").asString()).statusCode()).isEqualTo(404);
        assertThat(get(ready.get("posterUrl").asString()).statusCode()).isEqualTo(404);
    }

    @Test
    void aFileThatIsNotAVideoOrIsTooLongIsRefusedByTheCheck() {
        String notAVideo = upload("These are my holiday photos.".getBytes(StandardCharsets.UTF_8));
        await(() -> status(notAVideo).equals("FAILED"));
        JsonNode refused = api.get("/api/v1/media/videos/" + notAVideo, player.accessToken()).body();
        assertThat(refused.get("problem").asString()).isEqualTo("This file is not a video the app can play.");
        assertThat(refused.has("playbackUrl")).isFalse();
        assertThat(refused.has("durationMs")).isFalse();

        // Three minutes is the most; this one says it is a second over.
        String tooLong = upload(video(181, 500));
        await(() -> status(tooLong).equals("FAILED"));
        assertThat(api.get("/api/v1/media/videos/" + tooLong, player.accessToken()).text("problem"))
                .isEqualTo("This video is longer than a video can be.");
    }

    @Test
    void whatCanBeUploadedIsLimited() {
        String path = "/api/v1/media/videos/" + Ids.newId();

        Reply wrongKind = api.put(
                path, Map.of("source", "LIBRARY", "contentType", "application/pdf", "sizeBytes", 1000), player.accessToken());
        assertThat(wrongKind.status()).isEqualTo(400);
        assertThat(wrongKind.code()).isEqualTo("unsupported_video");
        Reply tooLarge = api.put(
                path, Map.of("source", "LIBRARY", "contentType", "video/mp4", "sizeBytes", 13 * 1024 * 1024), player.accessToken());
        assertThat(tooLarge.status()).isEqualTo(400);
        assertThat(tooLarge.code()).isEqualTo("video_too_large");
        assertThat(tooLarge.text("detail")).isEqualTo("A video can be 12 MB at most.");
        Reply empty = api.put(
                path, Map.of("source", "LIBRARY", "contentType", "video/mp4", "sizeBytes", 0), player.accessToken());
        assertThat(empty.status()).isEqualTo(400);
        assertThat(empty.code()).isEqualTo("validation_failed");
        assertThat(api.put(path, Map.of("contentType", "video/mp4", "sizeBytes", 5), player.accessToken()).code())
                .isEqualTo("validation_failed");
        assertThat(api.post(path + "/completion", null, player.accessToken()).code()).isEqualTo("video_not_found");

        // An id stands for one file.
        Map<String, Object> start = Map.of("source", "LIBRARY", "contentType", "video/mp4", "sizeBytes", 1000);
        assertThat(api.put(path, start, player.accessToken()).status()).isEqualTo(200);
        Reply another = api.put(
                path, Map.of("source", "LIBRARY", "contentType", "video/mp4", "sizeBytes", 2000), player.accessToken());
        assertThat(another.status()).isEqualTo(409);
        assertThat(another.code()).isEqualTo("video_mismatch");

        // Four videos a day in the test profile. The one above was the first.
        for (int i = 0; i < 3; i++) {
            assertThat(api.put("/api/v1/media/videos/" + Ids.newId(), start, player.accessToken()).status())
                    .isEqualTo(200);
        }
        Reply fifth = api.put("/api/v1/media/videos/" + Ids.newId(), start, player.accessToken());
        assertThat(fifth.status()).isEqualTo(429);
        assertThat(fifth.code()).isEqualTo("too_many_videos");
        // Continuing one of today's is not another video.
        assertThat(api.put(path, start, player.accessToken()).status()).isEqualTo(200);
    }

    @Test
    void aVideoThereIsNoRoomForIsRefused() {
        Map<String, Object> start = Map.of("source", "LIBRARY", "contentType", "video/mp4", "sizeBytes", 1000);
        String running = "/api/v1/media/videos/" + Ids.newId();
        String next = "/api/v1/media/videos/" + Ids.newId();
        assertThat(api.put(running, start, player.accessToken()).status()).isEqualTo(200);

        // Somebody else's videos take up all but 1500 bytes, the running upload included.
        SignedIn other = api.register(newEmail());
        String large = Ids.newId().toString();
        assertThat(api.put("/api/v1/media/videos/" + large, start, other.accessToken()).status()).isEqualTo(200);
        jdbc.update(
                "update video set size_bytes = ? - 1500 - (select sum(size_bytes) from video where id <> ?::uuid) where id = ?::uuid",
                properties.maxStored().toBytes(),
                large,
                large);
        try {
            assertThat(api.put(next, start, player.accessToken()).status()).isEqualTo(200);

            Reply full = api.put("/api/v1/media/videos/" + Ids.newId(), start, player.accessToken());
            assertThat(full.status()).isEqualTo(409);
            assertThat(full.code()).isEqualTo("video_storage_full");
            // What has started already has its room.
            assertThat(api.put(running, start, player.accessToken()).status()).isEqualTo(200);

            // A video that goes makes room for another.
            assertThat(api.delete(next, player.accessToken()).status()).isEqualTo(204);
            assertThat(api.put("/api/v1/media/videos/" + Ids.newId(), start, player.accessToken()).status())
                    .isEqualTo(200);
        } finally {
            jdbc.update("update video set size_bytes = 1000 where id = ?::uuid", large);
        }
    }

    @Test
    void aVideoHandedInForAReviewIsKeptUntilTheDecisionAndARejectedOneForAWhileAfter() {
        SignedIn reviewer = reviewer();
        UUID playerId = UUID.fromString(player.userId());

        // Turned down: it stays for a second look, thirty days.
        String rejected = uploadAndAwaitReady(video(10, 300));
        UUID firstSubject = Ids.newId();
        request(firstSubject, playerId, rejected);
        await(() -> video(rejected).get("underReview").asBoolean() && review(reviewer, firstSubject) != null);
        JsonNode review = review(reviewer, firstSubject);
        assertThat(review.get("videoId").asString()).isEqualTo(rejected);
        assertThat(api.get("/api/v1/media/videos/" + rejected, reviewer.accessToken()).body().has("playbackUrl"))
                .isTrue();
        assertThat(deleteAfter(rejected)).isNull();
        Reply inUse = api.delete("/api/v1/media/videos/" + rejected, player.accessToken());
        assertThat(inUse.status()).isEqualTo(409);
        assertThat(inUse.code()).isEqualTo("video_in_use");

        decide(reviewer, review, false);
        await(() -> status(rejected).equals("REJECTED"));
        assertThat(video(rejected).has("playbackUrl")).isTrue();
        assertThat(video(rejected).get("underReview").asBoolean()).isFalse();
        assertThat(deleteAfter(rejected))
                .isBetween(Instant.now().plus(Duration.ofDays(29)), Instant.now().plus(Duration.ofDays(31)));

        // Accepted: it stays, and its owner cannot remove it.
        String approved = uploadAndAwaitReady(video(10, 300));
        UUID secondSubject = Ids.newId();
        request(secondSubject, playerId, approved);
        await(() -> review(reviewer, secondSubject) != null && video(approved).get("underReview").asBoolean());
        decide(reviewer, review(reviewer, secondSubject), true);
        await(() -> status(approved).equals("APPROVED"));
        assertThat(deleteAfter(approved)).isNull();
        assertThat(api.delete("/api/v1/media/videos/" + approved, player.accessToken()).code()).isEqualTo("video_in_use");

        // What it was handed in for goes away undecided: nothing is made of the video any more.
        String withdrawn = uploadAndAwaitReady(video(10, 300));
        UUID thirdSubject = Ids.newId();
        request(thirdSubject, playerId, withdrawn);
        await(() -> video(withdrawn).get("underReview").asBoolean());
        publish(new ReviewWithdrawn(ReviewKind.HELD_XP, thirdSubject, playerId));
        await(() -> !video(withdrawn).get("underReview").asBoolean());
        assertThat(deleteAfter(withdrawn)).isBefore(Instant.now().plus(Duration.ofDays(2)));

        // When the thirty days are over the rejected one goes, file and all. The approved one stays.
        String rejectedFile = video(rejected).get("playbackUrl").asString();
        jdbc.update("update video set delete_after = now() - interval '1 minute' where id = ?::uuid", rejected);
        videos.removeDue();
        assertThat(api.get("/api/v1/media/videos/" + rejected, player.accessToken()).status()).isEqualTo(404);
        assertThat(get(rejectedFile).statusCode()).isEqualTo(404);
        assertThat(status(approved)).isEqualTo("APPROVED");

        // A review cannot hand in somebody else's video.
        SignedIn other = api.register(newEmail());
        UUID foreign = Ids.newId();
        request(foreign, UUID.fromString(other.userId()), withdrawn);
        await(() -> review(reviewer, foreign) != null);
        assertThat(video(withdrawn).get("underReview").asBoolean()).isFalse();
    }

    @Test
    void uploadsThatAreGivenUpAndVideosNothingIsMadeOfAreRemoved() {
        String givenUp = Ids.newId().toString();
        byte[] file = video(5, PART + 10);
        Reply started = api.put(
                "/api/v1/media/videos/" + givenUp,
                Map.of("source", "LIBRARY", "contentType", "video/quicktime", "sizeBytes", file.length),
                player.accessToken());
        put(started.body().get("parts").get(0).get("url").asString(), Arrays.copyOfRange(file, 0, PART));
        String unused = uploadAndAwaitReady(video(5, 200));

        // Both have a day.
        assertThat(deleteAfter(givenUp)).isBetween(Instant.now().plus(Duration.ofHours(23)), Instant.now().plus(Duration.ofHours(25)));
        assertThat(deleteAfter(unused)).isBetween(Instant.now().plus(Duration.ofHours(23)), Instant.now().plus(Duration.ofHours(25)));
        videos.removeDue();
        assertThat(status(unused)).isEqualTo("READY");

        jdbc.update("update video set delete_after = now() - interval '1 minute' where user_id = ?::uuid", player.userId());
        videos.removeDue();

        assertThat(count("video where user_id = ?::uuid", player.userId())).isZero();
        // The parts of the upload went with it: there is nothing to go on with.
        Reply again = api.put(
                "/api/v1/media/videos/" + givenUp,
                Map.of("source", "LIBRARY", "contentType", "video/quicktime", "sizeBytes", file.length),
                player.accessToken());
        assertThat(again.body().get("parts")).hasSize(2);
    }

    @Test
    void aCheckThatKeepsFailingGivesTheVideoUp() {
        String id = upload((ScriptedVideoInspector.header(5).replace("seconds=5", "crash") + "x").getBytes(StandardCharsets.UTF_8));

        // The check that follows the upload fails, and the video waits for the next one.
        await(() -> attempts(id) == 1 && status(id).equals("UPLOADED"));
        checks.check(UUID.fromString(id));
        checks.check(UUID.fromString(id));
        assertThat(attempts(id)).isEqualTo(3);
        assertThat(status(id)).isEqualTo("UPLOADED");

        // Three tries in the test profile's default. The fourth look gives it up.
        checks.checkWaiting();
        assertThat(status(id)).isEqualTo("FAILED");
        assertThat(video(id).get("problem").asString()).isEqualTo("We could not check this video. Try uploading it again.");
    }

    @Test
    void purgingAnAccountRemovesItsVideos() {
        String id = uploadAndAwaitReady(video(8, 400));
        String file = video(id).get("playbackUrl").asString();
        SignedIn bystander = api.register(newEmail());
        String kept = Ids.newId().toString();
        api.put(
                "/api/v1/media/videos/" + kept,
                Map.of("source", "LIBRARY", "contentType", "video/mp4", "sizeBytes", 100),
                bystander.accessToken());

        assertThat(api.delete("/api/v1/me", player.accessToken()).status()).isEqualTo(204);
        jdbc.update("update app_user set purge_after = now() - interval '1 minute' where id = ?::uuid", player.userId());
        purger.purgeDue();

        await(() -> count("video where user_id = ?::uuid", player.userId()) == 0);
        assertThat(get(file).statusCode()).isEqualTo(404);
        assertThat(count("video where id = ?::uuid", kept)).isEqualTo(1);
    }

    /** A test video of this many seconds, padded to this many bytes. */
    private static byte[] video(int seconds, int size) {
        byte[] file = new byte[size];
        Arrays.fill(file, (byte) '.');
        byte[] header = ScriptedVideoInspector.header(seconds).getBytes(StandardCharsets.ISO_8859_1);
        System.arraycopy(header, 0, file, 0, header.length);
        return file;
    }

    /** Uploads a file of one part as the player and says that it is whole. Returns the video's id. */
    private String upload(byte[] file) {
        String id = Ids.newId().toString();
        Reply started = api.put(
                "/api/v1/media/videos/" + id,
                Map.of("source", "LIBRARY", "contentType", "video/mp4", "sizeBytes", file.length),
                player.accessToken());
        assertThat(started.status()).isEqualTo(200);
        assertThat(put(started.body().get("parts").get(0).get("url").asString(), file)).isEqualTo(200);
        assertThat(api.post("/api/v1/media/videos/" + id + "/completion", null, player.accessToken()).status())
                .isEqualTo(200);
        return id;
    }

    private String uploadAndAwaitReady(byte[] file) {
        String id = upload(file);
        await(() -> status(id).equals("READY"));
        return id;
    }

    private JsonNode video(String id) {
        return api.get("/api/v1/media/videos/" + id, player.accessToken()).body();
    }

    private String status(String id) {
        return jdbc.queryForObject("select status from video where id = ?::uuid", String.class, id);
    }

    private int attempts(String id) {
        return jdbc.queryForObject("select check_attempts from video where id = ?::uuid", Integer.class, id);
    }

    private Instant deleteAfter(String id) {
        java.sql.Timestamp at =
                jdbc.queryForObject("select delete_after from video where id = ?::uuid", java.sql.Timestamp.class, id);
        return at == null ? null : at.toInstant();
    }

    /** Asks for a review that names a video, the way a module with something to verify will. */
    private void request(UUID subjectId, UUID userId, String videoId) {
        publish(new ReviewRequested(
                ReviewKind.HELD_XP,
                subjectId,
                userId,
                Instant.now(),
                "A lift with a video.",
                List.of("Bench Press: 140 kg × 1."),
                UUID.fromString(videoId)));
    }

    /** Events between modules are stored with the transaction that publishes them. */
    private void publish(Object event) {
        new TransactionTemplate(transactions).executeWithoutResult(status -> publisher.publishEvent(event));
    }

    private void decide(SignedIn reviewer, JsonNode review, boolean approved) {
        assertThat(api.put(
                                "/api/v1/admin/reviews/" + review.get("id").asString() + "/decision",
                                Map.of("approved", approved),
                                reviewer.accessToken())
                        .status())
                .isEqualTo(204);
    }

    /** The open review of this subject as a reviewer sees it, or null when there is none. */
    private JsonNode review(SignedIn reviewer, UUID subjectId) {
        for (JsonNode review : api.get("/api/v1/admin/reviews", reviewer.accessToken()).body()) {
            if (review.get("subjectId").asString().equals(subjectId.toString())) {
                return review;
            }
        }
        return null;
    }

    /** The admin of this test class. Whichever test needs them first signs them up. */
    private SignedIn reviewer() {
        try {
            return api.login(REVIEWER_EMAIL, TestApi.PASSWORD);
        } catch (AssertionError notSignedUpYet) {
            return api.register(REVIEWER_EMAIL);
        }
    }

    /** Sends bytes to a signed address the way a phone does: a plain PUT, no credentials. */
    private int put(String url, byte[] body) {
        try {
            return http.send(
                            HttpRequest.newBuilder(URI.create(url))
                                    .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
                                    .build(),
                            HttpResponse.BodyHandlers.discarding())
                    .statusCode();
        } catch (IOException e) {
            throw new AssertionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private HttpResponse<byte[]> get(String url, String... headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).GET();
        if (headers.length > 0) {
            request.headers(headers);
        }
        try {
            return http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new AssertionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private int count(String tableAndWhere, String id) {
        return jdbc.queryForObject("select count(*) from " + tableAndWhere, Integer.class, id);
    }

    private static void await(BooleanSupplier condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        while (!condition.getAsBoolean()) {
            if (Instant.now().isAfter(deadline)) {
                throw new AssertionError("still not true after 10 seconds");
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }
}

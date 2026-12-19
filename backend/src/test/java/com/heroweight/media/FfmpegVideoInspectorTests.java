package com.heroweight.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.heroweight.media.config.MediaProperties;
import com.heroweight.media.video.VideoInspector;
import com.heroweight.media.video.VideoInspector.Inspection;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

/**
 * The real check, with the real ffprobe and ffmpeg. It runs where they are installed, which CI
 * makes sure of, and is skipped where they are not. The video it looks at is made by ffmpeg
 * itself: two seconds of a test pattern.
 */
class FfmpegVideoInspectorTests {

    @TempDir
    static Path work;

    static Path video;

    @BeforeAll
    static void makeAVideo() throws Exception {
        assumeTrue(runs("ffprobe", "-version") && runs("ffmpeg", "-version"), "ffprobe and ffmpeg are not installed");
        video = work.resolve("pattern.mp4");
        assertThat(runs(
                        "ffmpeg", "-v", "error", "-f", "lavfi", "-i", "testsrc=duration=2:size=320x240:rate=15",
                        "-pix_fmt", "yuv420p", "-metadata", "creation_time=2026-11-01T10:00:00Z", video.toString()))
                .isTrue();
    }

    @Test
    void aVideoSaysHowLongAndHowBigItIsAndGivesAPosterFrame() throws IOException {
        VideoInspector inspector = inspector();

        Optional<Inspection> inspection = inspector.inspect(video);

        assertThat(inspection).isPresent();
        assertThat(inspection.get().durationMs()).isBetween(1_900L, 2_100L);
        assertThat(inspection.get().width()).isEqualTo(320);
        assertThat(inspection.get().height()).isEqualTo(240);
        assertThat(inspection.get().recordedAt()).isEqualTo("2026-11-01T10:00:00Z");

        Path poster = work.resolve("poster.jpg");
        assertThat(inspector.poster(video, inspection.get(), poster)).isTrue();
        // A JPEG starts with these two bytes.
        byte[] picture = Files.readAllBytes(poster);
        assertThat(picture.length).isGreaterThan(500);
        assertThat(picture[0]).isEqualTo((byte) 0xFF);
        assertThat(picture[1]).isEqualTo((byte) 0xD8);
    }

    @Test
    void aFileThatIsNotAVideoIsNotOne() throws IOException {
        Path text = work.resolve("notes.mp4");
        Files.writeString(text, "Leg day: squats, lunges, regret.");
        Path empty = work.resolve("empty.mp4");
        Files.createFile(empty);

        assertThat(inspector().inspect(text)).isEmpty();
        assertThat(inspector().inspect(empty)).isEmpty();
    }

    /** The inspector the service uses, which is not public, with the programs taken from the path. */
    private static VideoInspector inspector() {
        MediaProperties properties = new MediaProperties(
                null,
                List.of(),
                DataSize.ofMegabytes(1),
                DataSize.ofMegabytes(1),
                Duration.ofMinutes(3),
                DataSize.ofMegabytes(5),
                1,
                Duration.ofHours(1),
                Duration.ofMinutes(1),
                Duration.ofHours(1),
                Duration.ofHours(1),
                Duration.ofDays(1),
                3,
                Duration.ofSeconds(60),
                "ffprobe",
                "ffmpeg");
        try {
            Constructor<?> constructor = Class.forName("com.heroweight.media.video.FfmpegVideoInspector")
                    .getDeclaredConstructor(MediaProperties.class);
            constructor.setAccessible(true);
            return (VideoInspector) constructor.newInstance(properties);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static boolean runs(String... command) {
        try {
            Process process = new ProcessBuilder(command)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            process.getOutputStream().close();
            return process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (IOException notInstalled) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}

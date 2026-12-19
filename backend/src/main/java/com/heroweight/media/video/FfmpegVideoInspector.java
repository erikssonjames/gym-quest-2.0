package com.heroweight.media.video;

import com.heroweight.media.config.MediaProperties;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Looks into video files with ffprobe and takes a frame with ffmpeg. Both have to be installed
 * where the service runs; the container image brings them, a developer machine needs them on the
 * path (or {@code heroweight.media.ffprobe} and {@code .ffmpeg} pointing at them).
 */
@Component
class FfmpegVideoInspector implements VideoInspector {

    private static final Logger log = LoggerFactory.getLogger(FfmpegVideoInspector.class);

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** The widest a poster is. It is shown in a list, not full screen. */
    private static final int POSTER_WIDTH = 720;

    private final String ffprobe;
    private final String ffmpeg;
    private final Duration timeout;

    FfmpegVideoInspector(MediaProperties properties) {
        this.ffprobe = properties.ffprobe();
        this.ffmpeg = properties.ffmpeg();
        this.timeout = properties.checkTimeout();
    }

    @Override
    public Optional<Inspection> inspect(Path video) {
        Result probe = run(List.of(
                ffprobe, "-v", "error", "-print_format", "json", "-show_format", "-show_streams",
                video.toString()));
        if (probe.exitCode() != 0) {
            // ffprobe ran and could make nothing of the file.
            return Optional.empty();
        }
        JsonNode described = JSON.readTree(probe.output());
        JsonNode picture = null;
        for (JsonNode stream : described.path("streams")) {
            // A cover image in a music file is a video stream too, of one frame.
            boolean still = stream.path("disposition").path("attached_pic").asInt(0) == 1;
            if ("video".equals(stream.path("codec_type").asString("")) && !still) {
                picture = stream;
                break;
            }
        }
        double seconds = number(described.path("format").path("duration"));
        if (picture == null || seconds <= 0 || picture.path("width").asInt(0) <= 0 || picture.path("height").asInt(0) <= 0) {
            return Optional.empty();
        }
        int width = picture.path("width").asInt();
        int height = picture.path("height").asInt();
        if (filmedSideways(picture)) {
            int turned = width;
            width = height;
            height = turned;
        }
        return Optional.of(new Inspection(
                Math.round(seconds * 1000), width, height, recordedAt(described.path("format").path("tags"))));
    }

    @Override
    public boolean poster(Path video, Inspection inspection, Path poster) {
        // A second in, where there is one: the very first frame is often black.
        double at = Math.min(1.0, inspection.durationMs() / 2000.0);
        Result frame = run(List.of(
                ffmpeg, "-nostdin", "-v", "error", "-y",

                "-ss", String.format(Locale.ROOT, "%.3f", at),
                "-i", video.toString(),
                "-frames:v", "1",
                "-vf", "scale='min(" + POSTER_WIDTH + ",iw)':-2",
                "-q:v", "4",
                poster.toString()));
        boolean made = frame.exitCode() == 0 && Files.isRegularFile(poster);
        if (!made) {
            log.atWarn().addKeyValue("exitCode", frame.exitCode()).log("no poster frame could be taken");
        }
        return made;
    }

    /** Phones store a video filmed upright as a sideways picture and a note to turn it. */
    private static boolean filmedSideways(JsonNode stream) {
        double rotation = number(stream.path("tags").path("rotate"));
        for (JsonNode sideData : stream.path("side_data_list")) {
            if (sideData.has("rotation")) {
                rotation = number(sideData.path("rotation"));
            }
        }
        return Math.abs(Math.round(rotation)) % 180 == 90;
    }

    private static Instant recordedAt(JsonNode tags) {
        String written = tags.path("creation_time").asString("");
        if (written.isBlank()) {
            // What iPhones write next to it, with the time zone the video was filmed in.
            written = tags.path("com.apple.quicktime.creationdate").asString("");
        }
        try {
            return written.isBlank() ? null : OffsetDateTime.parse(written).toInstant();
        } catch (DateTimeParseException unreadable) {
            return null;
        }
    }

    /** ffprobe writes numbers as text. */
    private static double number(JsonNode node) {
        try {
            return node.isMissingNode() || node.isNull() ? 0 : Double.parseDouble(node.asString("0"));
        } catch (NumberFormatException notANumber) {
            return 0;
        }
    }

    private record Result(int exitCode, String output) {}

    private Result run(List<String> command) {
        Path output = null;
        try {
            output = Files.createTempFile("heroweight-ffmpeg", ".out");
            Process process = new ProcessBuilder(command)
                    .redirectOutput(output.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            // Neither of them is to wait for somebody typing.
            process.getOutputStream().close();
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new IllegalStateException(command.getFirst() + " did not finish in " + timeout);
            }
            return new Result(process.exitValue(), Files.readString(output, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(command.getFirst() + " could not be run. Is it installed?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(command.getFirst() + " was interrupted", e);
        } finally {
            if (output != null) {
                try {
                    Files.deleteIfExists(output);
                } catch (IOException leftBehind) {
                    // The temp directory is cleaned by the system.
                }
            }
        }
    }
}

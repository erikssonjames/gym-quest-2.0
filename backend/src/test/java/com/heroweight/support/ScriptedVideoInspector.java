package com.heroweight.support;

import com.heroweight.media.video.VideoInspector;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;

/**
 * Stands in for ffprobe and ffmpeg, so that tests of the upload need neither. A test "video" is a
 * file that says in its first line what the inspector is to find:
 *
 * <pre>GQVIDEO seconds=12 width=1080 height=1920</pre>
 *
 * Anything else is not a video. {@code GQVIDEO crash} makes the inspection itself fail.
 */
public class ScriptedVideoInspector implements VideoInspector {

    private static final String MARK = "GQVIDEO ";

    /** The beginning of a test video of this length. Pad it to whatever size the test needs. */
    public static String header(int seconds) {
        return MARK + "seconds=" + seconds + " width=1080 height=1920\n";
    }

    @Override
    public Optional<Inspection> inspect(Path video) {
        String line = firstLine(video);
        if (!line.startsWith(MARK)) {
            return Optional.empty();
        }
        if (line.contains("crash")) {
            throw new IllegalStateException("the scripted inspector was told to fail");
        }
        long seconds = 0;
        int width = 0;
        int height = 0;
        for (String word : line.substring(MARK.length()).trim().split(" ")) {
            String[] pair = word.split("=");
            switch (pair[0]) {
                case "seconds" -> seconds = Long.parseLong(pair[1]);
                case "width" -> width = Integer.parseInt(pair[1]);
                case "height" -> height = Integer.parseInt(pair[1]);
                default -> throw new IllegalArgumentException("unknown word in a test video: " + word);
            }
        }
        return Optional.of(new Inspection(seconds * 1000, width, height, Instant.parse("2026-11-01T10:00:00Z")));
    }

    @Override
    public boolean poster(Path video, Inspection inspection, Path poster) {
        try {
            Files.writeString(poster, "a poster of " + firstLine(video));
            return true;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String firstLine(Path video) {
        try (InputStream in = Files.newInputStream(video)) {
            String start = new String(in.readNBytes(200), StandardCharsets.ISO_8859_1);
            int end = start.indexOf('\n');
            return end < 0 ? start : start.substring(0, end);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}

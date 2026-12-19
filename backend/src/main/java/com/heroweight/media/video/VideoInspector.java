package com.heroweight.media.video;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;

/**
 * Looks into a video file. The service does it with ffprobe and ffmpeg; tests put something in its
 * place that needs neither.
 */
public interface VideoInspector {

    /**
     * What a video file says about itself.
     *
     * @param width as it is shown, so already turned if the file says it was filmed sideways
     * @param recordedAt when the file says it was recorded, or null if it does not say
     */
    record Inspection(long durationMs, int width, int height, Instant recordedAt) {}

    /**
     * Reads a file. Empty when it is not a video that can be read. Throws when the file could not
     * be looked at, which says nothing about the file.
     */
    Optional<Inspection> inspect(Path video);

    /**
     * Writes one frame of the video to {@code poster} as a JPEG. Returns false when no frame could
     * be had; a video without a poster is still a video.
     */
    boolean poster(Path video, Inspection inspection, Path poster);
}

package com.heroweight.media.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/** Settings under {@code heroweight.media}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "heroweight.media")
public record MediaProperties(
        Storage storage,
        List<String> videoContentTypes,
        DataSize maxVideoSize,
        DataSize maxStored,
        Duration maxVideoDuration,
        DataSize partSize,
        int dailyVideos,
        Duration uploadUrlTtl,
        Duration playbackUrlTtl,
        Duration uploadWindow,
        Duration unusedRetention,
        Duration rejectedRetention,
        int maxCheckAttempts,
        Duration checkTimeout,
        String ffprobe,
        String ffmpeg) {

    public MediaProperties {
        videoContentTypes = List.copyOf(videoContentTypes);
    }

    /**
     * The S3-compatible store: Cloudflare R2 in production, S3Mock from docker compose locally.
     *
     * @param endpoint where the backend reaches the store
     * @param publicEndpoint where phones and browsers reach the same store; upload and playback
     *     addresses are signed for it
     */
    public record Storage(String endpoint, String publicEndpoint, String bucket, String accessKey, String secretKey) {}
}

package com.heroweight.usertest;

import com.heroweight.media.video.VideoInspector;
import com.heroweight.support.RecordingMailer;
import com.heroweight.support.RecordingPushSender;
import com.heroweight.support.ScriptedCoach;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * What the service runs with while the players of the user test are prepared: a clock that can be
 * set, and stand-ins for the mail server, the push service, the AI and the programs that look into videos.
 */
@TestConfiguration(proxyBeanMethods = false)
class PreparationConfiguration {

    /** The one video the prepared players hand in. It is a real one, so a browser plays it. */
    static final String PROOF = "/usertest/proof.mp4";

    private static final String POSTER = "/usertest/proof.jpg";

    @Bean
    @Primary
    MovableClock movableClock() {
        return new MovableClock();
    }

    @Bean
    @Primary
    RecordingMailer recordingMailer() {
        return new RecordingMailer();
    }

    @Bean
    @Primary
    RecordingPushSender recordingPushSender() {
        return new RecordingPushSender();
    }

    @Bean
    @Primary
    ScriptedCoach scriptedCoach() {
        return new ScriptedCoach();
    }

    /** Knows the one video there is, so that preparing needs no ffmpeg. */
    @Bean
    @Primary
    VideoInspector proofInspector() {
        return new VideoInspector() {
            @Override
            public Optional<Inspection> inspect(Path video) {
                return Optional.of(new Inspection(6_000, 360, 640, null));
            }

            @Override
            public boolean poster(Path video, Inspection inspection, Path poster) {
                try {
                    Files.write(poster, resource(POSTER));
                    return true;
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        };
    }

    static byte[] resource(String name) {
        try (InputStream in = PreparationConfiguration.class.getResourceAsStream(name)) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

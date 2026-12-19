package com.heroweight.notifications.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code heroweight.notifications}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "heroweight.notifications")
public record NotificationProperties(Push push) {

    /**
     * How a push leaves: through Expo's push service, which passes it on to Apple and Google.
     *
     * @param enabled without it nothing is sent, and the list in the app is all there is
     * @param url where Expo takes pushes in
     * @param accessToken the token Expo asks for when the project has push security switched on, or blank
     * @param receiptsAfter how long after sending Expo is asked what became of a push
     * @param receiptsKept how long Expo keeps that answer; a push older than this is no longer asked about
     */
    public record Push(
            boolean enabled,
            String url,
            String accessToken,
            Duration timeout,
            Duration receiptsAfter,
            Duration receiptsKept,
            int devicesPerPlayer) {}
}

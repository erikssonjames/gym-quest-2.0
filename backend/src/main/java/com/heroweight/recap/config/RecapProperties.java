package com.heroweight.recap.config;

import java.time.Duration;
import java.time.LocalTime;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code heroweight.recap}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "heroweight.recap")
public record RecapProperties(LocalTime readyAt, Duration settle, int perRun, Duration retryAfter) {}

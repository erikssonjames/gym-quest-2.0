package com.gymquest.operations.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code gymquest.operations}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "gymquest.operations")
public record OperationsProperties(Duration settleAfter, Duration checkTimeout, int examplesKept) {}

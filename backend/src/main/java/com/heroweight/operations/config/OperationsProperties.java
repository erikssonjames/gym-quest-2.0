package com.heroweight.operations.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code heroweight.operations}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "heroweight.operations")
public record OperationsProperties(Duration settleAfter, Duration checkTimeout, int examplesKept) {}

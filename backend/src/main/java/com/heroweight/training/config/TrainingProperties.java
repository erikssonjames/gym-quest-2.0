package com.heroweight.training.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code heroweight.training}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "heroweight.training")
public record TrainingProperties(Duration abandonedWorkoutRetention) {}

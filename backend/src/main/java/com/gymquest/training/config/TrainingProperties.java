package com.gymquest.training.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code gymquest.training}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "gymquest.training")
public record TrainingProperties(Duration abandonedWorkoutRetention) {}

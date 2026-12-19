package com.heroweight.social.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code heroweight.social}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "heroweight.social")
public record SocialProperties(
        int feedPageSize,
        int playersListed,
        int commentsPageSize,
        int commentsPerHour,
        int reportsPerDay,
        int levelPostEvery,
        int workoutExercisesListed) {}

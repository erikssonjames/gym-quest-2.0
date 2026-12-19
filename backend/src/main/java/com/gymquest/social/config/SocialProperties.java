package com.gymquest.social.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code gymquest.social}. The values and what they mean are in application.yaml. */
@ConfigurationProperties(prefix = "gymquest.social")
public record SocialProperties(
        int feedPageSize,
        int playersListed,
        int commentsPageSize,
        int commentsPerHour,
        int reportsPerDay,
        int levelPostEvery,
        int workoutExercisesListed) {}

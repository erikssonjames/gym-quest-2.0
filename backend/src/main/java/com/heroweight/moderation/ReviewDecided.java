package com.heroweight.moderation;

import java.util.UUID;

/**
 * A reviewer decided a review. Published once per review; the decision is final. The module that
 * asked for the review acts on it, and has to cope with the thing being gone by now.
 *
 * @param userId the player the review was about
 * @param reviewerId who decided
 * @param note what the reviewer wrote down, or null
 * @param videoId the video that went with the review, or null
 */
public record ReviewDecided(
        ReviewKind kind, UUID subjectId, UUID userId, boolean approved, UUID reviewerId, String note, UUID videoId) {}

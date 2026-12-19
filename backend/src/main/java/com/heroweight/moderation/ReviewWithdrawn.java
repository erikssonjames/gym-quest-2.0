package com.heroweight.moderation;

import java.util.UUID;

/**
 * The thing a review was asked for is gone, or no longer needs deciding: a held workout that its
 * player deleted. The review leaves the queue undecided. This can arrive before the request it
 * withdraws, and then keeps that request from opening a review.
 */
public record ReviewWithdrawn(ReviewKind kind, UUID subjectId, UUID userId) {}

package com.heroweight.social;

import java.util.UUID;

/**
 * A player asked to follow somebody whose account is private. The follow waits until that player
 * accepts it; {@link FollowStarted} follows if they do.
 */
public record FollowRequested(UUID followerId, UUID followeeId) {}

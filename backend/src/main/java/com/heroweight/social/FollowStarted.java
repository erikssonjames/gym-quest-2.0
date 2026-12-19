package com.heroweight.social;

import java.util.UUID;

/**
 * One player follows another from now on.
 *
 * @param accepted whether it had been a request, which the followee has now accepted. False for a
 *     follow of a public account, which is in place at once.
 */
public record FollowStarted(UUID followerId, UUID followeeId, boolean accepted) {}

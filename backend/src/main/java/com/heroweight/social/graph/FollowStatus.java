package com.heroweight.social.graph;

/** Where a follow stands. */
public enum FollowStatus {
    /** It waits for the followee, whose account is private, to accept it. */
    REQUESTED,
    /** It is in place. */
    FOLLOWING
}

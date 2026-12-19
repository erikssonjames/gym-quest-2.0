package com.heroweight.social.feed;

/** What a post is about. */
public enum PostKind {
    /** A session its player chose to share. The only kind that is asked for; the others post themselves. */
    WORKOUT,
    /** A rank reached, or a level that is a round number. */
    LEVEL,
    /** Something earned once: a badge's tier, a step of the journey, a skill quest. */
    REWARD,
    /** Personal records a workout set. */
    RECORD,
    /** A set a reviewer accepted onto a leaderboard. */
    LEADERBOARD
}

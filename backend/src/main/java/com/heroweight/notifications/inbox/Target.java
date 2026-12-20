package com.heroweight.notifications.inbox;

/** Where a tap on a notification leads. The app knows the screen for each. */
public enum Target {
    /** A post, named by the notification. */
    POST,
    /** A player's page, named by the notification. */
    PLAYER,
    /** The requests to follow the player. */
    FOLLOW_REQUESTS,
    BADGES,
    QUESTS,
    LEADERBOARDS,
    /** A session of the player's, named by the notification. */
    SESSION,
    /** The player's account standing. */
    STANDING,
    /** A weekly report, named by the notification. */
    WEEKLY_REPORT,
    /** Nowhere: the sentence is all there is, because the thing it is about is gone. */
    NONE
}

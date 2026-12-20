package com.heroweight.notifications.inbox;

/** What a notification is about. Each belongs to a group a player can switch the push of on and off. */
public enum NotificationKind {
    /** Somebody asked to follow the player, whose account is private. */
    FOLLOW_REQUEST(Group.FOLLOWS, "Follow request"),
    /** Somebody follows the player. */
    NEW_FOLLOWER(Group.FOLLOWS, "New follower"),
    /** Somebody the player asked to follow let them. */
    FOLLOW_ACCEPTED(Group.FOLLOWS, "Request accepted"),
    /** Somebody reacted to a post of the player's. */
    REACTION(Group.REACTIONS, "New reaction"),
    /** Somebody commented on a post of the player's. */
    COMMENT(Group.COMMENTS, "New comment"),
    /** The player reached a tier of a badge. */
    BADGE(Group.REWARDS, "Badge tier reached"),
    /**
     * A reviewer decided about something of the player's: held XP, a video, an appeal, something
     * they reported, or a post or a comment of theirs that was reported.
     */
    REVIEW(Group.REVIEWS, "A reviewer decided"),
    /** A reviewer sanctioned the player, or lifted a sanction. */
    SANCTION(Group.REVIEWS, "Account standing"),
    /** The report of the week that ended can be read. */
    WEEKLY_REPORT(Group.REPORTS, "Your week");

    /** What a player switches the push of on and off. */
    public enum Group {
        FOLLOWS,
        REACTIONS,
        COMMENTS,
        REWARDS,
        REVIEWS,
        REPORTS
    }

    private final Group group;
    private final String title;

    NotificationKind(Group group, String title) {
        this.group = group;
        this.title = title;
    }

    public Group group() {
        return group;
    }

    /** What a push of this kind is headed with. */
    public String title() {
        return title;
    }
}

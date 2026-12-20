package com.heroweight.notifications.inbox;

import com.heroweight.identity.AccountPurged;
import com.heroweight.identity.PictureRemoved;
import com.heroweight.identity.UserDirectory;
import com.heroweight.moderation.ReviewDecided;
import com.heroweight.moderation.SanctionImposed;
import com.heroweight.moderation.SanctionLifted;
import com.heroweight.notifications.push.PushDevices;
import com.heroweight.platform.LogKeys;
import com.heroweight.quests.RewardEarned;
import com.heroweight.quests.RewardKind;
import com.heroweight.recap.WeeklyReportReady;
import com.heroweight.social.ContentRemoved;
import com.heroweight.social.FollowRequested;
import com.heroweight.social.FollowStarted;
import com.heroweight.social.PostCommented;
import com.heroweight.social.PostReacted;
import com.heroweight.social.ReportAnswered;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What players are told about, and in which words. Every notification follows an event of the
 * module the thing happened in: somebody followed, reacted or commented, a badge tier was reached,
 * a reviewer decided or sanctioned, a report was answered, the report of a week is there.
 *
 * <p>Each of these can be heard twice and tells the player once: a notification names what it is
 * about, and the inbox keeps one per name.
 */
@Component
class NotificationEvents {

    private static final Logger log = LoggerFactory.getLogger(NotificationEvents.class);

    /** As much of a comment or a headline as a notification quotes. */
    private static final int QUOTED = 80;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH);

    private final Inbox inbox;
    private final PushDevices devices;
    private final UserDirectory users;

    NotificationEvents(Inbox inbox, PushDevices devices, UserDirectory users) {
        this.inbox = inbox;
        this.devices = devices;
        this.users = users;
    }

    @ApplicationModuleListener
    void on(FollowRequested event) {
        as(event.followeeId(), () -> inbox.tell(
                event.followeeId(),
                NotificationKind.FOLLOW_REQUEST,
                event.followerId(),
                "%s wants to follow you.".formatted(nameOf(event.followerId())),
                Target.FOLLOW_REQUESTS,
                null,
                "follow-request:" + event.followerId()));
    }

    /** A follow of a public account tells whoever is followed. An accepted request tells whoever asked. */
    @ApplicationModuleListener
    void on(FollowStarted event) {
        if (event.accepted()) {
            as(event.followerId(), () -> inbox.tell(
                    event.followerId(),
                    NotificationKind.FOLLOW_ACCEPTED,
                    event.followeeId(),
                    "%s accepted your request. You follow them now.".formatted(nameOf(event.followeeId())),
                    Target.PLAYER,
                    event.followeeId(),
                    "follow-accepted:" + event.followeeId()));
        } else {
            as(event.followeeId(), () -> inbox.tell(
                    event.followeeId(),
                    NotificationKind.NEW_FOLLOWER,
                    event.followerId(),
                    "%s follows you.".formatted(nameOf(event.followerId())),
                    Target.PLAYER,
                    event.followerId(),
                    "follower:" + event.followerId()));
        }
    }

    @ApplicationModuleListener
    void on(PostReacted event) {
        as(event.authorId(), () -> inbox.tell(
                event.authorId(),
                NotificationKind.REACTION,
                event.reactorId(),
                "%s reacted to your post \"%s\".".formatted(nameOf(event.reactorId()), quoted(event.headline())),
                Target.POST,
                event.postId(),
                "reaction:%s:%s".formatted(event.postId(), event.reactorId())));
    }

    @ApplicationModuleListener
    void on(PostCommented event) {
        as(event.authorId(), () -> inbox.tell(
                event.authorId(),
                NotificationKind.COMMENT,
                event.commenterId(),
                "%s commented: \"%s\"".formatted(nameOf(event.commenterId()), quoted(event.text())),
                Target.POST,
                event.postId(),
                "comment:" + event.commentId()));
    }

    /** A badge's tier pays by itself, so nothing else tells the player. A quest they claimed themselves. */
    @ApplicationModuleListener
    void on(RewardEarned event) {
        if (event.kind() == RewardKind.BADGE) {
            as(event.userId(), () -> inbox.tell(
                    event.userId(),
                    NotificationKind.BADGE,
                    null,
                    String.format(Locale.ENGLISH, "You reached %s. +%,d XP.", event.name(), event.xp()),
                    Target.BADGES,
                    null,
                    "reward:" + event.rewardId()));
        }
    }

    /** What the week was, and nothing about what it was not. */
    @ApplicationModuleListener
    void on(WeeklyReportReady event) {
        String sessions = event.sessions() == 1 ? "1 session" : event.sessions() + " sessions";
        String text = String.format(
                Locale.ENGLISH,
                "Your week of %s is ready to read: %s and %,d XP.",
                event.week().format(DAY),
                sessions,
                event.xp());
        as(event.userId(), () -> inbox.tell(
                event.userId(),
                NotificationKind.WEEKLY_REPORT,
                null,
                text,
                Target.WEEKLY_REPORT,
                event.reportId(),
                "weekly-report:" + event.reportId()));
    }

    @ApplicationModuleListener
    void on(ReviewDecided event) {
        String note = event.note() == null ? "" : " The reviewer wrote: \"%s\"".formatted(event.note());
        String text;
        Target target;
        UUID targetId = null;
        switch (event.kind()) {
            case HELD_XP -> {
                text = event.approved()
                        ? "The XP of a session that was held has been paid."
                        : "The held XP of a session was turned down.";
                target = Target.SESSION;
                targetId = event.subjectId();
            }
            case QUEST_VIDEO -> {
                text = event.approved()
                        ? "Your video for a skill quest was accepted. The quest can be claimed."
                        : "Your video for a skill quest was turned down." + note;
                target = Target.QUESTS;
            }
            case RECORD_VIDEO -> {
                text = event.approved()
                        ? "Your video was accepted. Your set is on the leaderboard."
                        : "Your video for a leaderboard was turned down." + note;
                target = Target.LEADERBOARDS;
            }
            case APPEAL -> {
                if (event.approved()) {
                    // The sanction is lifted, and that tells the player.
                    return;
                }
                text = "Your appeal was turned down." + note;
                target = Target.STANDING;
            }
            default -> {
                // A report is answered to whoever made it, and whoever loses a post or a comment
                // over it is told of that. Social says both.
                return;
            }
        }
        String said = text;
        UUID leadsTo = targetId;
        as(event.userId(), () -> inbox.tell(
                event.userId(),
                NotificationKind.REVIEW,
                null,
                said,
                target,
                leadsTo,
                "review:%s:%s".formatted(event.kind(), event.subjectId())));
    }

    /** Whoever reported something hears what the reviewer made of it. */
    @ApplicationModuleListener
    void on(ReportAnswered event) {
        String thing = switch (event.subject()) {
            case POST -> "a post";
            case COMMENT -> "a comment";
            case PLAYER -> "a player";
        };
        String text;
        if (!event.upheld()) {
            text = "A reviewer looked at your report of %s and left things as they are.".formatted(thing);
        } else {
            text = switch (event.subject()) {
                case POST -> "A reviewer agreed with your report of a post. It is off the feed.";
                case COMMENT -> "A reviewer agreed with your report of a comment. It was removed.";
                case PLAYER -> "A reviewer agreed with your report of a player.";
            };
        }
        as(event.reporterId(), () -> inbox.tell(
                event.reporterId(),
                NotificationKind.REVIEW,
                null,
                text,
                Target.NONE,
                null,
                "report:" + event.reportId()));
    }

    /** Whoever a reviewer took a post or a comment from hears of it, with what it said. */
    @ApplicationModuleListener
    void on(ContentRemoved event) {
        boolean comment = event.postId() != null;
        String text = comment
                ? "A reviewer removed your comment \"%s\" after it was reported.".formatted(quoted(event.text()))
                : "A reviewer took your post \"%s\" off the feed after it was reported.".formatted(quoted(event.text()));
        as(event.userId(), () -> inbox.tell(
                event.userId(),
                NotificationKind.REVIEW,
                null,
                text,
                comment ? Target.POST : Target.NONE,
                event.postId(),
                "removed:" + event.subjectId()));
    }

    /** Whoever a reviewer took a profile picture from hears of it. */
    @ApplicationModuleListener
    void on(PictureRemoved event) {
        as(event.userId(), () -> inbox.tell(
                event.userId(),
                NotificationKind.REVIEW,
                null,
                "A reviewer took your profile picture down. You are shown by an avatar again.",
                Target.NONE,
                null,
                "picture-removed:" + event.pictureId()));
    }

    @ApplicationModuleListener
    void on(SanctionImposed event) {
        String text = switch (event.kind()) {
            case XP_REVERSAL -> "A reviewer took back the XP of one of your sessions.";
            case LEADERBOARD_EXCLUSION -> "A reviewer has left you out of leaderboards.";
            case BAN -> "Your account has been banned. You can appeal in the app.";
        };
        as(event.userId(), () -> inbox.tell(
                event.userId(),
                NotificationKind.SANCTION,
                null,
                text,
                Target.STANDING,
                null,
                "sanction:" + event.sanctionId()));
    }

    @ApplicationModuleListener
    void on(SanctionLifted event) {
        String text = switch (event.kind()) {
            case XP_REVERSAL -> "The XP of one of your sessions was given back.";
            case LEADERBOARD_EXCLUSION -> "You are back on the leaderboards.";
            case BAN -> "The ban on your account was lifted.";
        };
        as(event.userId(), () -> inbox.tell(
                event.userId(),
                NotificationKind.SANCTION,
                null,
                text,
                Target.STANDING,
                null,
                "sanction-lifted:" + event.sanctionId()));
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            inbox.eraseAllOf(event.userId());
            devices.eraseAllOf(event.userId());
            log.info("notification data erased");
        });
    }

    /** The name a player goes by, or a word for one who has not picked a name. */
    private String nameOf(UUID userId) {
        String username = users.usernamesOf(List.of(userId)).get(userId);
        return username == null ? "Somebody" : username;
    }

    private static String quoted(String text) {
        String oneLine = text.replaceAll("\\s+", " ").strip();
        return oneLine.length() <= QUOTED ? oneLine : oneLine.substring(0, QUOTED - 1).stripTrailing() + "…";
    }

    /** Runs the handling of an event with the user it is about in the log keys. */
    private static void as(UUID userId, Runnable handling) {
        MDC.put(LogKeys.USER_ID, userId.toString());
        try {
            handling.run();
        } finally {
            MDC.remove(LogKeys.USER_ID);
        }
    }
}

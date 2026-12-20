package com.heroweight.notifications.web;

import com.heroweight.notifications.inbox.Inbox;
import com.heroweight.notifications.inbox.Notification;
import com.heroweight.notifications.inbox.NotificationKind;
import com.heroweight.notifications.inbox.Target;
import com.heroweight.notifications.push.PushPlatform;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The request and response bodies of the notification endpoints. */
final class NotificationDtos {

    private NotificationDtos() {}

    @Schema(name = "Notification", description = "One thing the player was told.")
    record NotificationResponse(
            @NotNull UUID id,
            @Schema(
                            description = "FOLLOW_REQUEST, NEW_FOLLOWER, FOLLOW_ACCEPTED: about who follows whom. "
                                    + "REACTION, COMMENT: about a post of the player's. BADGE: a badge tier reached. "
                                    + "REVIEW: a reviewer decided about held XP, a video, an appeal, something the player "
                                    + "reported, or a post or a comment of theirs. SANCTION: a "
                                    + "sanction was imposed or lifted. WEEKLY_REPORT: the report of the week that "
                                    + "ended can be read.")
                    @NotNull
                    NotificationKind kind,
            @Schema(description = "What it says, a sentence to show as it is.") @NotNull String text,
            @Schema(description = "The player who did it. Missing when nobody did.") UUID actorId,
            @Schema(
                            description = "Where a tap leads. POST, PLAYER, SESSION and WEEKLY_REPORT name which one in `targetId`; "
                                    + "NONE leads nowhere; the others are a screen of their own.")
                    @NotNull
                    Target target,
            UUID targetId,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean read,
            @NotNull Instant createdAt) {

        static NotificationResponse of(Notification notification) {
            return new NotificationResponse(
                    notification.getId(),
                    notification.getKind(),
                    notification.getText(),
                    notification.getActorId(),
                    notification.getTarget(),
                    notification.getTargetId(),
                    notification.isRead(),
                    notification.getCreatedAt());
        }
    }

    @Schema(name = "NotificationPage", description = "One stretch of the player's notifications, the newest first.")
    record PageResponse(
            @NotNull List<NotificationResponse> notifications,
            @Schema(description = "How many the player has not read, in the whole list.", requiredMode = RequiredMode.REQUIRED)
                    long unread,
            @Schema(description = "What to pass as `before` for the stretch after this one. Missing at the end.")
                    UUID next) {

        static PageResponse of(Inbox.Page page) {
            return new PageResponse(
                    page.notifications().stream().map(NotificationResponse::of).toList(), page.unread(), page.next());
        }
    }

    @Schema(name = "UnreadNotifications")
    record UnreadResponse(@Schema(requiredMode = RequiredMode.REQUIRED) long unread) {}

    @Schema(name = "MarkNotificationsReadRequest")
    record ReadRequest(
            @Schema(description = "The newest notification the player has seen. Everything up to it counts as read.")
                    @NotNull
                    UUID upTo) {}

    @Schema(
            name = "NotificationSettings",
            description = "Which notifications are pushed to the player's phones. The list in the app holds every "
                    + "notification either way.")
    record SettingsBody(
            @Schema(description = "Somebody follows the player, asks to, or accepted their request.") @NotNull
                    Boolean follows,
            @Schema(description = "Somebody reacted to a post of the player's.") @NotNull Boolean reactions,
            @Schema(description = "Somebody commented on a post of the player's.") @NotNull Boolean comments,
            @Schema(description = "A badge tier was reached.") @NotNull Boolean rewards,
            @Schema(description = "A reviewer decided about something of the player's, or sanctioned them.") @NotNull
                    Boolean reviews,
            @Schema(
                            description = "The report of a week can be read. Always there in an answer. Left out of a "
                                    + "request it stays as it is.")
                    Boolean reports) {

        static SettingsBody of(Map<NotificationKind.Group, Boolean> pushed) {
            return new SettingsBody(
                    pushed.get(NotificationKind.Group.FOLLOWS),
                    pushed.get(NotificationKind.Group.REACTIONS),
                    pushed.get(NotificationKind.Group.COMMENTS),
                    pushed.get(NotificationKind.Group.REWARDS),
                    pushed.get(NotificationKind.Group.REVIEWS),
                    pushed.get(NotificationKind.Group.REPORTS));
        }

        Map<NotificationKind.Group, Boolean> pushed() {
            Map<NotificationKind.Group, Boolean> pushed = new EnumMap<>(NotificationKind.Group.class);
            pushed.put(NotificationKind.Group.FOLLOWS, follows);
            pushed.put(NotificationKind.Group.REACTIONS, reactions);
            pushed.put(NotificationKind.Group.COMMENTS, comments);
            pushed.put(NotificationKind.Group.REWARDS, rewards);
            pushed.put(NotificationKind.Group.REVIEWS, reviews);
            if (reports != null) {
                pushed.put(NotificationKind.Group.REPORTS, reports);
            }
            return pushed;
        }
    }

    @Schema(name = "PushDeviceRequest")
    record DeviceRequest(
            @Schema(description = "The token Expo gave the phone: `ExponentPushToken[...]`.") @NotBlank @Size(max = 250)
                    String token,
            @NotNull PushPlatform platform) {}
}

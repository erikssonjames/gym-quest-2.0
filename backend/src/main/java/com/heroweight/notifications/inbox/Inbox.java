package com.heroweight.notifications.inbox;

import com.heroweight.notifications.push.PushDelivery;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What players are told. A notification is a row in the player's list first; that list is the
 * record, and what the app shows. A push is the same sentence sent to the player's phones on top,
 * when they want pushes of that group. A push that does not arrive loses nothing: the row is there
 * when the app is next opened.
 */
@Service
public class Inbox {

    private static final Logger log = LoggerFactory.getLogger(Inbox.class);

    /** Higher than every id: the list read from its newest entry. */
    private static final UUID FROM_THE_TOP = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");

    /** As many notifications as one answer lists. */
    static final int PAGE_SIZE = 30;

    /**
     * One stretch of a player's notifications.
     *
     * @param unread how many the player has not read, in the whole list
     * @param next what to ask for the stretch after it with, or null at the end
     */
    public record Page(List<Notification> notifications, long unread, UUID next) {}

    private final NotificationRepository notifications;
    private final NotificationSettingsRepository settings;
    private final PushDelivery push;
    private final IdLocks locks;
    private final Clock clock;

    Inbox(
            NotificationRepository notifications,
            NotificationSettingsRepository settings,
            PushDelivery push,
            IdLocks locks,
            Clock clock) {
        this.notifications = notifications;
        this.settings = settings;
        this.push = push;
        this.locks = locks;
        this.clock = clock;
    }

    /**
     * Tells a player something, once: the same thing a second time, by its {@code dedupeKey},
     * changes nothing.
     *
     * @param actorId the player who did it, or null
     * @param targetId which post, player or session a tap leads to, or null
     */
    @Transactional
    public void tell(
            UUID userId,
            NotificationKind kind,
            UUID actorId,
            String text,
            Target target,
            UUID targetId,
            String dedupeKey) {
        // One notification to a player at a time, so that the same thing is not written twice.
        locks.lock(userId);
        if (notifications.existsByUserIdAndDedupeKey(userId, dedupeKey)) {
            return;
        }
        Notification notification = notifications.save(new Notification(
                Ids.newId(), userId, kind, actorId, text, target, targetId, dedupeKey, clock.instant()));
        log.atInfo()
                .addKeyValue("notificationId", notification.getId())
                .addKeyValue("notificationKind", kind)
                .log("notification written");
        boolean pushed = settings.findById(userId)
                .map(wanted -> wanted.pushes(kind.group()))
                .orElse(true);
        if (pushed) {
            push.afterCommit(notification);
        }
    }

    /** A stretch of the player's notifications, the newest first. */
    @Transactional(readOnly = true)
    public Page list(UUID userId, UUID before) {
        // One more than a page, to know whether there is another.
        List<Notification> found =
                notifications.findOlder(userId, before == null ? FROM_THE_TOP : before, Limit.of(PAGE_SIZE + 1));
        boolean more = found.size() > PAGE_SIZE;
        List<Notification> page = more ? found.subList(0, PAGE_SIZE) : found;
        return new Page(page, unread(userId), more ? page.getLast().getId() : null);
    }

    @Transactional(readOnly = true)
    public long unread(UUID userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }

    /** Marks every notification up to this one as read. Returns how many the player has not read then. */
    @Transactional
    public long markRead(UUID userId, UUID upTo) {
        notifications.markRead(userId, upTo, clock.instant());
        return unread(userId);
    }

    /** Which groups of notifications are pushed to the player's phones. Without a word from them, all. */
    @Transactional(readOnly = true)
    public Map<NotificationKind.Group, Boolean> pushed(UUID userId) {
        NotificationSettings wanted =
                settings.findById(userId).orElseGet(() -> new NotificationSettings(userId, clock.instant()));
        Map<NotificationKind.Group, Boolean> pushed = new EnumMap<>(NotificationKind.Group.class);
        for (NotificationKind.Group group : NotificationKind.Group.values()) {
            pushed.put(group, wanted.pushes(group));
        }
        return pushed;
    }

    @Transactional
    public void setPushed(UUID userId, Map<NotificationKind.Group, Boolean> pushed) {
        locks.lock(userId);
        Instant now = clock.instant();
        NotificationSettings wanted =
                settings.findById(userId).orElseGet(() -> settings.save(new NotificationSettings(userId, now)));
        wanted.update(
                pushed.get(NotificationKind.Group.FOLLOWS),
                pushed.get(NotificationKind.Group.REACTIONS),
                pushed.get(NotificationKind.Group.COMMENTS),
                pushed.get(NotificationKind.Group.REWARDS),
                pushed.get(NotificationKind.Group.REVIEWS),
                // An app from before there were reports does not say.
                pushed.getOrDefault(
                        NotificationKind.Group.REPORTS, wanted.pushes(NotificationKind.Group.REPORTS)),
                now);
    }

    /** Removes what a user was told and what others were told about them, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        notifications.deleteAllOf(userId);
        settings.findById(userId).ifPresent(settings::delete);
    }
}

package com.heroweight.notifications.push;

import com.heroweight.identity.SignedInDevices;
import com.heroweight.notifications.config.NotificationProperties;
import com.heroweight.notifications.inbox.Notification;
import com.heroweight.platform.AfterCommit;
import com.heroweight.platform.Ids;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sends a notification to its player's phones, and learns from the push service which phones to
 * forget.
 *
 * <p>A push is best effort. It goes out once the notification is stored, off the thread that
 * stored it, and a push that fails is logged and not tried again: the notification is in the
 * player's list, which is what counts. A phone only gets a push while the session it registered
 * with is signed in.
 */
@Service
public class PushDelivery {

    private static final Logger log = LoggerFactory.getLogger(PushDelivery.class);

    /** As many receipts as one run of the job asks for. */
    private static final int RECEIPTS_PER_RUN = 1000;

    private final PushDeviceRepository devices;
    private final PushTicketRepository tickets;
    private final PushSender sender;
    private final SignedInDevices signedIn;
    private final NotificationProperties properties;
    private final Clock clock;

    PushDelivery(
            PushDeviceRepository devices,
            PushTicketRepository tickets,
            PushSender sender,
            SignedInDevices signedIn,
            NotificationProperties properties,
            Clock clock) {
        this.devices = devices;
        this.tickets = tickets;
        this.sender = sender;
        this.signedIn = signedIn;
        this.properties = properties;
        this.clock = clock;
    }

    /** Pushes a notification once the transaction that wrote it has committed. */
    public void afterCommit(Notification notification) {
        if (!sender.enabled()) {
            return;
        }
        UUID userId = notification.getUserId();
        Map<String, String> data = new HashMap<>();
        data.put("notificationId", notification.getId().toString());
        data.put("target", notification.getTarget().name());
        if (notification.getTargetId() != null) {
            data.put("targetId", notification.getTargetId().toString());
        }
        String title = notification.getKind().title();
        String body = notification.getText();
        AfterCommit.run("sending a push", () -> send(userId, title, body, data));
    }

    /** Sends one push to every phone of a player that is still signed in. */
    void send(UUID userId, String title, String body, Map<String, String> data) {
        List<PushDevice> known = devices.findByUserIdOrderByUpdatedAtDesc(userId);
        if (known.isEmpty()) {
            return;
        }
        Set<UUID> live = signedIn.among(known.stream().map(PushDevice::getSessionId).collect(Collectors.toSet()));
        List<PushDevice> reached = known.stream()
                .filter(device -> live.contains(device.getSessionId()))
                .toList();
        if (reached.isEmpty()) {
            return;
        }
        List<PushSender.Ticket> answered = sender.send(reached.stream()
                .map(device -> new PushSender.Message(device.getToken(), title, body, data))
                .toList());
        Instant now = clock.instant();
        int sent = 0;
        for (int i = 0; i < reached.size() && i < answered.size(); i++) {
            PushDevice device = reached.get(i);
            PushSender.Ticket ticket = answered.get(i);
            if (ticket.accepted()) {
                tickets.save(new PushTicket(Ids.newId(), device.getId(), ticket.receiptId(), now));
                sent++;
            } else {
                refused(device.getId(), ticket.error());
            }
        }
        log.atInfo().addKeyValue("pushes", sent).addKeyValue("devices", reached.size()).log("push sent");
    }

    /**
     * Asks the push service what became of the pushes that were sent a while ago. A phone that is
     * no longer registered is forgotten; anything else that went wrong is logged for a person to
     * read. Returns how many receipts came back.
     */
    @Transactional
    public int checkReceipts() {
        if (!sender.enabled()) {
            return 0;
        }
        Instant now = clock.instant();
        // What the service no longer knows about cannot be asked for.
        tickets.deleteSentBefore(now.minus(properties.push().receiptsKept()));
        List<PushTicket> due = tickets.findBySentAtBeforeOrderBySentAt(
                now.minus(properties.push().receiptsAfter()), Limit.of(RECEIPTS_PER_RUN));
        if (due.isEmpty()) {
            return 0;
        }
        Map<String, PushSender.Receipt> receipts =
                sender.receipts(due.stream().map(PushTicket::getReceiptId).toList());
        List<UUID> answered = new ArrayList<>();
        for (PushTicket ticket : due) {
            PushSender.Receipt receipt = receipts.get(ticket.getReceiptId());
            if (receipt == null) {
                continue;
            }
            answered.add(ticket.getId());
            if (receipt.error() != null) {
                refused(ticket.getDeviceId(), receipt.error());
            }
        }
        tickets.deleteAllByIdInBatch(answered);
        return answered.size();
    }

    /** A push was not taken. A phone that is no longer registered is forgotten, with what was sent to it. */
    private void refused(UUID deviceId, String error) {
        if (PushSender.DEVICE_NOT_REGISTERED.equals(error)) {
            devices.findById(deviceId).ifPresent(devices::delete);
            log.atInfo().addKeyValue("deviceId", deviceId).log("push device forgotten: no longer registered");
        } else {
            log.atWarn().addKeyValue("deviceId", deviceId).addKeyValue("pushError", error).log("push refused");
        }
    }
}

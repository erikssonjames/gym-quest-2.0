package com.heroweight.support;

import com.heroweight.notifications.push.PushSender;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Stands in for Expo's push service in tests and keeps what was "sent", so a test can read the
 * push a phone would have got. A token says how the service treats it: one that contains
 * {@code refused} is turned away when the push is sent, and one that contains {@code lapsed} is
 * taken in and later reported as no longer registered.
 */
public class RecordingPushSender implements PushSender {

    private final List<Message> sent = new CopyOnWriteArrayList<>();
    private final Map<String, String> tokenOfReceipt = new ConcurrentHashMap<>();

    @Override
    public List<Ticket> send(List<Message> messages) {
        List<Ticket> tickets = new ArrayList<>();
        for (Message message : messages) {
            if (message.to().contains("refused")) {
                tickets.add(new Ticket(null, DEVICE_NOT_REGISTERED));
                continue;
            }
            sent.add(message);
            String receiptId = UUID.randomUUID().toString();
            tokenOfReceipt.put(receiptId, message.to());
            tickets.add(new Ticket(receiptId, null));
        }
        return tickets;
    }

    @Override
    public Map<String, Receipt> receipts(Collection<String> receiptIds) {
        Map<String, Receipt> receipts = new HashMap<>();
        for (String id : receiptIds) {
            String token = tokenOfReceipt.get(id);
            if (token != null) {
                receipts.put(id, new Receipt(token.contains("lapsed") ? DEVICE_NOT_REGISTERED : null));
            }
        }
        return receipts;
    }

    public List<Message> sentTo(String token) {
        return sent.stream().filter(message -> message.to().equals(token)).toList();
    }

    /**
     * The newest push to a token whose text contains {@code part}. A push goes out just after the
     * notification was stored, so this waits a moment for it.
     */
    public Message await(String token, String part) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
        while (Instant.now().isBefore(deadline)) {
            List<Message> matching = sentTo(token).stream()
                    .filter(message -> message.body().contains(part))
                    .toList();
            if (!matching.isEmpty()) {
                return matching.getLast();
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
        throw new AssertionError("no push about \"" + part + "\" to " + token + "; got " + sentTo(token));
    }
}

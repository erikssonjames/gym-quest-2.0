package com.heroweight.notifications.push;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Hands pushes to the service that delivers them, and asks that service what became of them. In
 * production that is Expo's push service; without it configured nothing is sent.
 */
public interface PushSender {

    /** The error that says a phone no longer takes pushes for this app: it is forgotten. */
    String DEVICE_NOT_REGISTERED = "DeviceNotRegistered";

    /**
     * One push to one phone.
     *
     * @param to the token the phone was given
     * @param data what the app gets with it, to know where a tap leads
     */
    record Message(String to, String title, String body, Map<String, String> data) {}

    /**
     * What the service said to one push when it took it in.
     *
     * @param receiptId what to ask for the receipt with, or null when the push was refused
     * @param error why it was refused, or null
     */
    record Ticket(String receiptId, String error) {

        public boolean accepted() {
            return receiptId != null;
        }
    }

    /** @param error why the push did not reach Apple or Google, or null when it did */
    record Receipt(String error) {}

    /** Whether anything is sent at all. Where pushing is switched off, nobody is asked to send. */
    default boolean enabled() {
        return true;
    }

    /** Sends these pushes. The answer has one ticket per message, in the same order. */
    List<Ticket> send(List<Message> messages);

    /** What became of the pushes with these receipt ids. One that is not known yet is left out. */
    Map<String, Receipt> receipts(Collection<String> receiptIds);
}

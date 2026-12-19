package com.heroweight.notifications.push;

import com.heroweight.notifications.config.NotificationProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Expo's push service, spoken to over HTTP. A push is posted to {@code /send} and answered with a
 * ticket; what became of it is asked for at {@code /getReceipts} a while later.
 *
 * <p>Nothing is tried twice here. A request that fails is the caller's to log: the notification
 * is in the player's list either way.
 */
class ExpoPushSender implements PushSender {

    /** Expo takes this many pushes in one request, and this many receipt ids. */
    static final int MAX_MESSAGES = 100;

    static final int MAX_RECEIPTS = 1000;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final NotificationProperties.Push properties;
    private final HttpClient http;

    ExpoPushSender(NotificationProperties.Push properties) {
        this.properties = properties;
        this.http = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    @Override
    public List<Ticket> send(List<Message> messages) {
        List<Ticket> tickets = new ArrayList<>();
        for (int from = 0; from < messages.size(); from += MAX_MESSAGES) {
            List<Message> batch = messages.subList(from, Math.min(from + MAX_MESSAGES, messages.size()));
            List<Map<String, Object>> body = new ArrayList<>();
            for (Message message : batch) {
                Map<String, Object> push = new LinkedHashMap<>();
                push.put("to", message.to());
                push.put("title", message.title());
                push.put("body", message.body());
                push.put("data", message.data());
                push.put("sound", "default");
                // Android shows nothing for a channel the phone does not have. The app makes this one.
                push.put("channelId", "default");
                body.add(push);
            }
            JsonNode data = post("/send", body).path("data");
            if (!data.isArray() || data.size() != batch.size()) {
                throw new IllegalStateException("Expo answered %d pushes with %s.".formatted(batch.size(), data));
            }
            for (JsonNode ticket : data) {
                tickets.add("ok".equals(ticket.path("status").asString(""))
                        ? new Ticket(ticket.path("id").asString(), null)
                        : new Ticket(null, errorOf(ticket)));
            }
        }
        return tickets;
    }

    @Override
    public Map<String, Receipt> receipts(Collection<String> receiptIds) {
        Map<String, Receipt> receipts = new HashMap<>();
        List<String> ids = List.copyOf(receiptIds);
        for (int from = 0; from < ids.size(); from += MAX_RECEIPTS) {
            List<String> batch = ids.subList(from, Math.min(from + MAX_RECEIPTS, ids.size()));
            JsonNode data = post("/getReceipts", Map.of("ids", batch)).path("data");
            for (String id : batch) {
                JsonNode receipt = data.path(id);
                if (receipt.isObject()) {
                    receipts.put(
                            id, new Receipt("ok".equals(receipt.path("status").asString("")) ? null : errorOf(receipt)));
                }
            }
        }
        return receipts;
    }

    /** The code Expo names an error by, or what it wrote about it when it names none. */
    private static String errorOf(JsonNode answer) {
        String code = answer.path("details").path("error").asString("");
        return code.isEmpty() ? answer.path("message").asString("unknown") : code;
    }

    private JsonNode post(String path, Object body) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(properties.url() + path))
                .timeout(properties.timeout())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        if (properties.accessToken() != null && !properties.accessToken().isBlank()) {
            request.header("Authorization", "Bearer " + properties.accessToken());
        }
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "Expo answered %s with %d: %s".formatted(path, response.statusCode(), response.body()));
            }
            return JSON.readTree(response.body());
        } catch (IOException e) {
            throw new IllegalStateException("Expo could not be reached at " + path, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while talking to Expo", e);
        }
    }
}

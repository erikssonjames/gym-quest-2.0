package com.heroweight.notifications.push;

import com.heroweight.notifications.config.NotificationProperties;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class PushConfig {

    private static final Logger log = LoggerFactory.getLogger(PushConfig.class);

    /**
     * Pushes go out through Expo when that is switched on (heroweight.notifications.push.enabled).
     * Without it nothing is sent and nothing is forgotten: a notification is in the player's list
     * either way, and the phones stay registered for the day pushing is switched on.
     */
    @Bean
    PushSender expoPush(NotificationProperties properties) {
        if (properties.push().enabled()) {
            return new ExpoPushSender(properties.push());
        }
        log.warn("push is switched off (heroweight.notifications.push.enabled); notifications stay in the app");
        return new PushSender() {
            @Override
            public boolean enabled() {
                return false;
            }

            @Override
            public List<Ticket> send(List<Message> messages) {
                return List.of();
            }

            @Override
            public Map<String, Receipt> receipts(Collection<String> receiptIds) {
                return Map.of();
            }
        };
    }
}

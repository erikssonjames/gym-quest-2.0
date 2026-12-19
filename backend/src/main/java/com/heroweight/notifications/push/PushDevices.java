package com.heroweight.notifications.push;

import com.heroweight.notifications.config.NotificationProperties;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The phones pushes go to. A phone names itself once and says, every time the app starts signed
 * in, which token it has and who is signed in on it. Signing out takes the phone off the list.
 */
@Service
public class PushDevices {

    private static final Logger log = LoggerFactory.getLogger(PushDevices.class);

    /** What Expo hands a phone: {@code ExponentPushToken[...]}, or the newer {@code ExpoPushToken[...]}. */
    private static final Pattern EXPO_TOKEN = Pattern.compile("Expo(nent)?PushToken\\[[^\\[\\]\\s]{1,200}]");

    private final PushDeviceRepository devices;
    private final NotificationProperties properties;
    private final IdLocks locks;
    private final Clock clock;

    PushDevices(PushDeviceRepository devices, NotificationProperties properties, IdLocks locks, Clock clock) {
        this.devices = devices;
        this.properties = properties;
        this.locks = locks;
        this.clock = clock;
    }

    /**
     * Registers a phone for the player who is signed in on it, or brings what is known of it up to
     * date. A phone belongs to whoever registered it last, and a token to one phone.
     */
    @Transactional
    public void register(UUID userId, UUID sessionId, UUID deviceId, String token, PushPlatform platform) {
        if (!EXPO_TOKEN.matcher(token).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "invalid_push_token", "That is not an Expo push token.");
        }
        locks.lock(deviceId);
        Instant now = clock.instant();
        // The app was installed again on the same phone: the token is the same, the name it gave itself is new.
        Optional<PushDevice> sameToken =
                devices.findByToken(token).filter(other -> !other.getId().equals(deviceId));
        if (sameToken.isPresent()) {
            devices.delete(sameToken.get());
            devices.flush();
        }
        devices.findById(deviceId)
                .ifPresentOrElse(
                        device -> device.register(userId, sessionId, token, platform, now),
                        () -> devices.save(new PushDevice(deviceId, userId, sessionId, token, platform, now)));
        devices.flush();
        // Phones that were never signed out pile up otherwise. The ones heard from last stay.
        List<PushDevice> all = devices.findByUserIdOrderByUpdatedAtDesc(userId);
        if (all.size() > properties.push().devicesPerPlayer()) {
            devices.deleteAll(all.subList(properties.push().devicesPerPlayer(), all.size()));
        }
        log.atInfo().addKeyValue("deviceId", deviceId).addKeyValue("pushPlatform", platform).log("push device registered");
    }

    /** Takes a phone off the player's list, when they sign out on it. Fine when it was not on it. */
    @Transactional
    public void remove(UUID userId, UUID deviceId) {
        locks.lock(deviceId);
        devices.findById(deviceId)
                .filter(device -> device.getUserId().equals(userId))
                .ifPresent(device -> {
                    devices.delete(device);
                    log.atInfo().addKeyValue("deviceId", deviceId).log("push device removed");
                });
    }

    /** Forgets every phone of a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        devices.deleteByUserId(userId);
    }
}

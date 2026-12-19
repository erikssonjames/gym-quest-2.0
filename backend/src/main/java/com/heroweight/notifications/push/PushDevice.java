package com.heroweight.notifications.push;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A phone a push can go to. The phone names the row once, when the app is installed, and tells
 * the token it was given whenever it is signed in. The row says who is signed in on the phone and
 * with which auth session: a push goes out only while that session lasts.
 */
@Entity
@Table(name = "push_device")
public class PushDevice extends AssignedIdEntity {

    private UUID userId;
    private UUID sessionId;
    private String token;

    @Enumerated(EnumType.STRING)
    private PushPlatform platform;

    private Instant createdAt;
    private Instant updatedAt;

    protected PushDevice() {}

    public PushDevice(UUID id, UUID userId, UUID sessionId, String token, PushPlatform platform, Instant now) {
        super(id);
        this.userId = userId;
        this.sessionId = sessionId;
        this.token = token;
        this.platform = platform;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** The phone says again who is signed in on it, and which token it has now. */
    public void register(UUID userId, UUID sessionId, String token, PushPlatform platform, Instant now) {
        this.userId = userId;
        this.sessionId = sessionId;
        this.token = token;
        this.platform = platform;
        this.updatedAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public String getToken() {
        return token;
    }
}

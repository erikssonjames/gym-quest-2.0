package com.heroweight.identity.session;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * One signed-in device. It lives from sign-in until sign-out, revocation or expiry, and its id is the
 * {@code sessionId} on log lines. Holds the hash of the refresh token that keeps the device signed in.
 */
@Entity
@Table(name = "auth_session")
public class AuthSession extends AssignedIdEntity {

    private UUID userId;
    private String refreshTokenHash;
    private String previousRefreshTokenHash;
    private Instant rotatedAt;
    private String deviceName;
    private String platform;
    private String appVersion;
    private Instant createdAt;
    private Instant lastSeenAt;
    private Instant expiresAt;
    private Instant revokedAt;

    protected AuthSession() {}

    public AuthSession(UUID id, UUID userId, String refreshTokenHash, String deviceName, Instant now, Instant expiresAt) {
        super(id);
        this.userId = userId;
        this.refreshTokenHash = refreshTokenHash;
        this.deviceName = deviceName;
        this.createdAt = now;
        this.lastSeenAt = now;
        this.expiresAt = expiresAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    public String getPreviousRefreshTokenHash() {
        return previousRefreshTokenHash;
    }

    public Instant getRotatedAt() {
        return rotatedAt;
    }

    /** Makes {@code newHash} the valid token and remembers the one it replaces. */
    public void rotate(String newHash, Instant now) {
        previousRefreshTokenHash = refreshTokenHash;
        refreshTokenHash = newHash;
        rotatedAt = now;
    }

    /** Swaps the valid token without touching the remembered one: the client never received the last one. */
    public void reissue(String newHash) {
        refreshTokenHash = newHash;
    }

    /** Records that the device was just heard from, and what it is running now. */
    public void seen(Instant now, Instant expiresAt, String platform, String appVersion) {
        this.lastSeenAt = now;
        this.expiresAt = expiresAt;
        if (platform != null) {
            this.platform = platform;
        }
        if (appVersion != null) {
            this.appVersion = appVersion;
        }
    }

    public boolean isActive(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    public String getDeviceName() {
        return deviceName;
    }

    public String getPlatform() {
        return platform;
    }

    public String getAppVersion() {
        return appVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastSeenAt() {
        return lastSeenAt;
    }
}

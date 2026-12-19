package com.heroweight.identity.account;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A six-digit code sent by email. Only its hash is stored. A user has at most one per purpose. */
@Entity
@Table(name = "email_code")
public class EmailCode extends AssignedIdEntity {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private EmailCodePurpose purpose;

    private String codeHash;
    private int attempts;
    private Instant createdAt;
    private Instant expiresAt;

    protected EmailCode() {}

    public EmailCode(UUID id, UUID userId, EmailCodePurpose purpose, String codeHash, Instant now, Instant expiresAt) {
        super(id);
        this.userId = userId;
        this.purpose = purpose;
        reissue(codeHash, now, expiresAt);
    }

    /** Replaces the code with a new one, as if this row had just been created. */
    public void reissue(String codeHash, Instant now, Instant expiresAt) {
        this.codeHash = codeHash;
        this.attempts = 0;
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public int getAttempts() {
        return attempts;
    }

    public void recordFailedAttempt() {
        attempts++;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}

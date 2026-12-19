package com.heroweight.identity.account;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A sign-up waiting for the code that was emailed to its address. It holds no password and is not an
 * account: the account is created, with the password given then, when the code is entered.
 */
@Entity
@Table(name = "pending_sign_up")
public class PendingSignUp extends AssignedIdEntity {

    private String email;
    private String codeHash;
    private int attempts;
    private Instant createdAt;
    private Instant expiresAt;

    protected PendingSignUp() {}

    public PendingSignUp(UUID id, String email, String codeHash, Instant now, Instant expiresAt) {
        super(id);
        this.email = email;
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

package com.heroweight.identity.account;

import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Ties an account to the id a sign-in provider gave the person, so the next sign-in finds the same account. */
@Entity
@Table(name = "social_login")
public class SocialLogin extends AssignedIdEntity {

    private UUID userId;

    @Enumerated(EnumType.STRING)
    private SocialProvider provider;

    private String subject;
    private String email;
    private Instant createdAt;

    protected SocialLogin() {}

    public SocialLogin(UUID id, UUID userId, SocialProvider provider, String subject, String email, Instant now) {
        super(id);
        this.userId = userId;
        this.provider = provider;
        this.subject = subject;
        this.email = email;
        this.createdAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public SocialProvider getProvider() {
        return provider;
    }
}

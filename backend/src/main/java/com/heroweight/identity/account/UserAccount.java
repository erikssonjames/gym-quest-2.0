package com.heroweight.identity.account;

import com.heroweight.identity.Role;
import com.heroweight.platform.AssignedIdEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** A person's account: how they sign in, who they are to other players, and what they may do. */
@Entity
@Table(name = "app_user")
public class UserAccount extends AssignedIdEntity {

    private String email;
    private Instant emailVerifiedAt;
    private String passwordHash;
    private String username;
    private String displayName;
    private String avatar;
    private String freeAvatar;
    private String cardStyle;
    private String freeCardStyle;
    private String timeZone;
    private int failedLogins;
    private Instant lockedUntil;
    private Instant deletionRequestedAt;
    private Instant purgeAfter;
    private Instant bannedAt;
    private Instant ageConfirmedAt;
    private String termsVersion;
    private Instant termsAcceptedAt;
    private BigDecimal bodyweightKg;
    private Instant bodyweightConsentedAt;
    private Instant bodyweightUpdatedAt;
    private Instant createdAt;
    private Instant updatedAt;

    @Version
    private int version;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_role", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role")
    @Enumerated(EnumType.STRING)
    private Set<Role> roles = new HashSet<>();

    protected UserAccount() {}

    /**
     * @param email an address the person has proven is theirs (by the emailed sign-up code, or because
     *     Google or Apple vouches for it), or null. An unproven address is never stored.
     */
    public UserAccount(UUID id, String email, Instant now) {
        super(id);
        this.email = email;
        this.emailVerifiedAt = email == null ? null : now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Emails are compared and stored in one form, so "Sam@Example.com" and "sam@example.com" are one account. */
    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    /** Sets or, with null, removes the password. Either way the count of wrong attempts starts over. */
    public void setPasswordHash(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.failedLogins = 0;
        this.lockedUntil = null;
        this.updatedAt = now;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username, Instant now) {
        this.username = username;
        this.updatedAt = now;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName, Instant now) {
        this.displayName = displayName;
        this.updatedAt = now;
    }

    /** The drawn avatar the player chose, by its name in the app, or null while they have chosen none. */
    public String getAvatar() {
        return avatar;
    }

    public String getCardStyle() {
        return cardStyle;
    }

    public String getFreeAvatar() {
        return freeAvatar;
    }

    public String getFreeCardStyle() {
        return freeCardStyle;
    }

    public void setLooks(String avatar, String card, boolean basicAvatar, boolean basicCard, Instant now) {
        if (avatar != null) {
            this.avatar = avatar;
            if (basicAvatar) {
                this.freeAvatar = avatar;
            }
        }
        if (card != null) {
            this.cardStyle = card;
            if (basicCard) {
                this.freeCardStyle = card;
            }
        }
        this.updatedAt = now;
    }

    /** The time zone the user's phone last named, as an IANA id, or null while none has. */
    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone, Instant now) {
        this.timeZone = timeZone;
        this.updatedAt = now;
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    /** Counts a wrong password. After {@code maxFailures} in a row, password sign-in is locked for a while. */
    public void recordFailedLogin(Instant now, int maxFailures, Duration lockDuration) {
        failedLogins++;
        if (failedLogins >= maxFailures) {
            failedLogins = 0;
            lockedUntil = now.plus(lockDuration);
        }
    }

    public void recordSuccessfulLogin() {
        if (failedLogins != 0 || lockedUntil != null) {
            failedLogins = 0;
            lockedUntil = null;
        }
    }

    public boolean isDeletionRequested() {
        return deletionRequestedAt != null;
    }

    public Instant getPurgeAfter() {
        return purgeAfter;
    }

    /**
     * The date of erasure is fixed here, when the user is told it, so a later change to the grace
     * period does not move a promise already made.
     */
    public void requestDeletion(Instant now, Instant purgeAfter) {
        this.deletionRequestedAt = now;
        this.purgeAfter = purgeAfter;
        this.updatedAt = now;
    }

    /** Cancels a pending deletion. Returns whether there was one. */
    public boolean restore(Instant now) {
        if (deletionRequestedAt == null) {
            return false;
        }
        deletionRequestedAt = null;
        purgeAfter = null;
        updatedAt = now;
        return true;
    }

    public boolean isBanned() {
        return bannedAt != null;
    }

    /** Returns whether the account was not banned before. */
    public boolean ban(Instant now) {
        if (bannedAt != null) {
            return false;
        }
        bannedAt = now;
        updatedAt = now;
        return true;
    }

    /** Returns whether the account was banned. */
    public boolean unban(Instant now) {
        if (bannedAt == null) {
            return false;
        }
        bannedAt = null;
        updatedAt = now;
        return true;
    }

    /** Whether the person has said how old they are, and was old enough. */
    public boolean isAgeConfirmed() {
        return ageConfirmedAt != null;
    }

    /** Writes down that the person was old enough when asked. The birth date they gave is not kept. */
    public void confirmAge(Instant now) {
        if (ageConfirmedAt == null) {
            ageConfirmedAt = now;
            updatedAt = now;
        }
    }

    /** The version of the terms the person agreed to, or null when they have agreed to none. */
    public String getTermsVersion() {
        return termsVersion;
    }

    public void acceptTerms(String version, Instant now) {
        if (!version.equals(termsVersion)) {
            termsVersion = version;
            termsAcceptedAt = now;
            updatedAt = now;
        }
    }

    /** What the player weighs, in kilograms, or null: it is theirs to tell and to take back. */
    public BigDecimal getBodyweightKg() {
        return bodyweightKg;
    }

    public boolean hasConsentedToBodyweight() {
        return bodyweightConsentedAt != null;
    }

    /** Keeps the weight. The first one also keeps the moment the player agreed to it being kept. */
    public void setBodyweight(BigDecimal kg, Instant now) {
        bodyweightKg = kg;
        bodyweightUpdatedAt = now;
        if (bodyweightConsentedAt == null) {
            bodyweightConsentedAt = now;
        }
        updatedAt = now;
    }

    /** Takes the agreement back: the weight goes with it. Returns whether there was one. */
    public boolean removeBodyweight(Instant now) {
        if (bodyweightKg == null) {
            return false;
        }
        bodyweightKg = null;
        bodyweightConsentedAt = null;
        bodyweightUpdatedAt = null;
        updatedAt = now;
        return true;
    }

    public Set<Role> getRoles() {
        return roles.isEmpty() ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(roles);
    }

    /** Returns whether the role was new. */
    public boolean grant(Role role, Instant now) {
        boolean added = roles.add(role);
        if (added) {
            updatedAt = now;
        }
        return added;
    }

    public void setRoles(Set<Role> newRoles, Instant now) {
        roles.retainAll(newRoles);
        roles.addAll(newRoles);
        updatedAt = now;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

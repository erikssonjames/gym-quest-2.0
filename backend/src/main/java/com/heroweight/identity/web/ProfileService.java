package com.heroweight.identity.web;

import com.heroweight.identity.AccountDeletionRequested;
import com.heroweight.identity.CurrentUser;
import com.heroweight.identity.Face;
import com.heroweight.identity.PictureRemoved;
import com.heroweight.identity.Role;
import com.heroweight.identity.SupporterAvatars;
import com.heroweight.identity.account.Consents;
import com.heroweight.identity.account.Passwords;
import com.heroweight.identity.account.ProfilePictures;
import com.heroweight.identity.account.UserAccount;
import com.heroweight.identity.account.UserAccountRepository;
import com.heroweight.identity.config.IdentityProperties;
import com.heroweight.identity.session.AuthSession;
import com.heroweight.identity.session.SessionService;
import com.heroweight.identity.web.AuthDtos.MeResponse;
import com.heroweight.identity.web.AuthDtos.PlayerResponse;
import com.heroweight.identity.web.AuthDtos.SessionResponse;
import com.heroweight.platform.AfterCommit;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.EmailContent;
import com.heroweight.platform.LogKeys;
import com.heroweight.platform.Mailer;
import com.heroweight.platform.Wording;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What a signed-in user does with their own account, and what an admin does with someone else's roles. */
@Service
class ProfileService {

    private static final Logger log = LoggerFactory.getLogger(ProfileService.class);

    // Handles that would let someone pose as the app or its staff.
    private static final Set<String> RESERVED_USERNAMES =
            Set.of("admin", "administrator", "heroweight", "moderator", "official", "staff", "support", "system");

    /** As many accounts as a search for players lists. */
    static final int MAX_PLAYERS = 20;

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private final UserAccountRepository users;
    private final AuthService auth;
    private final Passwords passwords;
    private final Consents consents;
    private final ProfilePictures pictures;
    private final SupporterAvatars supporterAvatars;
    private final SessionService sessions;
    private final IdentityProperties properties;
    private final Mailer mailer;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    ProfileService(
            UserAccountRepository users,
            AuthService auth,
            Passwords passwords,
            Consents consents,
            ProfilePictures pictures,
            SupporterAvatars supporterAvatars,
            SessionService sessions,
            IdentityProperties properties,
            Mailer mailer,
            ApplicationEventPublisher events,
            Clock clock) {
        this.users = users;
        this.auth = auth;
        this.passwords = passwords;
        this.consents = consents;
        this.pictures = pictures;
        this.supporterAvatars = supporterAvatars;
        this.sessions = sessions;
        this.properties = properties;
        this.mailer = mailer;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    MeResponse me(CurrentUser caller) {
        return auth.me(load(caller));
    }

    @Transactional
    MeResponse updateProfile(
            CurrentUser caller, String username, String displayName, String timeZone, String avatar) {
        UserAccount user = load(caller);
        Instant now = clock.instant();
        if (timeZone != null && !timeZone.equals(user.getTimeZone())) {
            user.setTimeZone(knownZone(timeZone), now);
        }
        if (displayName != null) {
            Wording.check(displayName);
            user.setDisplayName(cleanDisplayName(displayName), now);
        }
        if (avatar != null) {
            // Asked when it is put on, and not again: one that is worn stays on when Plus ends.
            if (avatar.startsWith(SupporterAvatars.PREFIX) && !avatar.equals(user.getAvatar())) {
                supporterAvatars.require(user.getId());
            }
            user.setAvatar(avatar, now);
            // One or the other: whoever picks an avatar wants to be shown by it.
            pictures.remove(user.getId());
        }
        if (username != null) {
            String handle = username.toLowerCase(Locale.ROOT);
            if (!handle.equals(user.getUsername())) {
                Wording.check(handle);
                if (RESERVED_USERNAMES.contains(handle) || users.existsByUsername(handle)) {
                    throw usernameTaken();
                }
                user.setUsername(handle, now);
            }
        }
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Someone took the name between the check above and this update.
            throw usernameTaken();
        }
        return auth.me(user);
    }

    /** Shows the player by a picture of their own. {@code image} has been through {@code PictureScaler}. */
    @Transactional
    MeResponse setPicture(CurrentUser caller, byte[] image) {
        UserAccount user = load(caller);
        pictures.replace(user.getId(), image);
        log.atInfo().addKeyValue("bytes", image.length).log("profile picture set");
        return auth.me(user);
    }

    /** Takes the player's own picture down. They are shown by their avatar again. */
    @Transactional
    MeResponse removePicture(CurrentUser caller) {
        UserAccount user = load(caller);
        pictures.remove(user.getId()).ifPresent(id -> log.info("profile picture removed"));
        return auth.me(user);
    }

    /** A reviewer takes somebody's picture down. The player is told; doing it again changes nothing. */
    @Transactional
    void takeDownPicture(UUID userId) {
        if (!users.existsById(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "user_not_found", "No such user.");
        }
        pictures.remove(userId).ifPresent(pictureId -> {
            events.publishEvent(new PictureRemoved(userId, pictureId));
            log.atInfo().addKeyValue("targetUserId", userId).log("profile picture taken down by a reviewer");
        });
    }

    /**
     * What an account from before the questions were asked says to go on, and what every account
     * says when the terms have changed: how old the person is, once, and that they agree to the
     * terms in force. Somebody too young is refused and the account stays as it was; the app then
     * offers to delete it.
     */
    @Transactional
    MeResponse consent(CurrentUser caller, LocalDate birthDate, String termsVersion) {
        UserAccount user = load(caller);
        consents.record(user, birthDate, termsVersion);
        log.info("terms accepted");
        return auth.me(user);
    }

    /**
     * Keeps what the player weighs. It is theirs to tell: the first time the request has to say
     * that they agree to it being kept ({@code docs/decisions/0035}).
     */
    @Transactional
    MeResponse setBodyweight(CurrentUser caller, BigDecimal kg, boolean consent) {
        UserAccount user = load(caller);
        if (!user.hasConsentedToBodyweight() && !consent) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "consent_required", "Agree to your weight being kept to save it.");
        }
        boolean first = !user.hasConsentedToBodyweight();
        user.setBodyweight(kg, clock.instant());
        if (first) {
            // The agreement is what is worth a line. The number is not logged.
            log.info("bodyweight consent given");
        }
        return auth.me(user);
    }

    /** Takes the agreement back. The weight is erased with it, at once. */
    @Transactional
    MeResponse removeBodyweight(CurrentUser caller) {
        UserAccount user = load(caller);
        if (user.removeBodyweight(clock.instant())) {
            log.info("bodyweight consent withdrawn");
        }
        return auth.me(user);
    }

    /** Sets a new password and signs out every other device. */
    @Transactional
    void changePassword(CurrentUser caller, String currentPassword, String newPassword) {
        UserAccount user = load(caller);
        if (user.hasPassword() && (currentPassword == null || !passwords.matches(currentPassword, user.getPasswordHash()))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "wrong_password", "Your current password is not right.");
        }
        user.setPasswordHash(passwords.hash(newPassword), clock.instant());
        sessions.revokeAllExcept(user.getId(), caller.sessionId());
        log.info("password changed");
    }

    @Transactional(readOnly = true)
    List<SessionResponse> sessions(CurrentUser caller) {
        return sessions.active(caller.userId()).stream()
                .map(session -> toResponse(session, caller))
                .toList();
    }

    @Transactional
    void revokeSession(CurrentUser caller, UUID sessionId) {
        if (!sessions.revoke(caller.userId(), sessionId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "session_not_found", "That device is already signed out.");
        }
    }

    /**
     * Starts the deletion of the caller's account: signed out everywhere now, erased after the grace
     * period unless they sign in again before then.
     */
    @Transactional
    void requestDeletion(CurrentUser caller) {
        UserAccount user = load(caller);
        Instant now = clock.instant();
        Instant purgeAfter = now.plus(properties.accountDeletionGrace());
        startDeletion(user, now, purgeAfter);
        log.atInfo().addKeyValue("purgeAfter", purgeAfter).log("account deletion requested");

        String to = user.getEmail();
        if (to != null) {
            String day = DAY.format(purgeAfter.atOffset(ZoneOffset.UTC));
            EmailContent content = EmailContent.titled("Your account will be deleted")
                    .paragraph("You asked us to delete your HeroWeight account. "
                            + "You have been signed out on all your devices.")
                    .paragraph("The account and everything in it will be erased on %s. ".formatted(day)
                            + "If you change your mind, sign in before then and the deletion is cancelled.")
                    .finePrint("If this was not you, sign in and change your password.");
            AfterCommit.run(
                    "sending the account deletion email",
                    () -> mailer.send(to, "Your HeroWeight account will be deleted", content));
        }
    }

    /**
     * An admin starts the deletion of somebody's account: for a person who asked by email and
     * cannot or will not use the app, with the same grace period and the same email as their own
     * request, or at once, for an account that should not exist, such as one of a child. "At once"
     * is the next run of the nightly clean-up, and no email names a date to come back by.
     */
    @Transactional
    void deleteAccount(CurrentUser admin, UUID userId, boolean immediately) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "user_not_found", "No such user."));
        if (admin.userId().equals(userId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "cannot_delete_self", "Delete your own account from the Account screen.");
        }
        Instant now = clock.instant();
        Instant purgeAfter = immediately ? now : now.plus(properties.accountDeletionGrace());
        startDeletion(user, now, purgeAfter);
        log.atInfo()
                .addKeyValue("targetUserId", userId)
                .addKeyValue("purgeAfter", purgeAfter)
                .log("account deletion started by an admin");

        String to = user.getEmail();
        if (to != null) {
            EmailContent content = EmailContent.titled("Your account will be deleted");
            if (immediately) {
                content.paragraph("Your HeroWeight account is being deleted. You have been signed out on all "
                                + "your devices, and the account and everything in it is erased within a day.")
                        .finePrint("If you think this is a mistake, answer this email.");
            } else {
                String day = DAY.format(purgeAfter.atOffset(ZoneOffset.UTC));
                content.paragraph("As you asked, we are deleting your HeroWeight account. "
                                + "You have been signed out on all your devices.")
                        .paragraph("The account and everything in it will be erased on %s. ".formatted(day)
                                + "If you change your mind, sign in before then and the deletion is cancelled.")
                        .finePrint("If you did not ask for this, sign in and answer this email.");
            }
            AfterCommit.run(
                    "sending the account deletion email",
                    () -> mailer.send(to, "Your HeroWeight account will be deleted", content));
        }
    }

    private void startDeletion(UserAccount user, Instant now, Instant purgeAfter) {
        user.requestDeletion(now, purgeAfter);
        sessions.revokeAll(user.getId());
        events.publishEvent(new AccountDeletionRequested(user.getId(), purgeAfter));
    }

    @Transactional
    void setRoles(CurrentUser admin, UUID userId, Set<Role> roles) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "user_not_found", "No such user."));
        if (admin.userId().equals(userId) && !roles.contains(Role.ADMIN)) {
            // Guards against the last admin locking everyone out by accident.
            throw new ApiException(
                    HttpStatus.CONFLICT, "cannot_demote_self", "Ask another admin to remove your admin role.");
        }
        user.setRoles(roles, clock.instant());
        log.atInfo()
                .addKeyValue("targetUserId", userId)
                .addKeyValue("roles", roles.stream().sorted().toList())
                .log("roles changed");
    }

    /** For reviewers: the accounts whose username starts like this, 20 at most. */
    @Transactional(readOnly = true)
    List<PlayerResponse> players(String usernamePrefix) {
        if (!usernamePrefix.matches("[A-Za-z0-9_]{1,20}")) {
            // No username looks like that.
            return List.of();
        }
        List<UserAccount> found = users.findByUsernameStartingWithOrderByUsername(
                usernamePrefix.toLowerCase(Locale.ROOT), Limit.of(MAX_PLAYERS));
        Map<UUID, Face> faces = pictures.facesOf(found);
        return found.stream().map(user -> toPlayer(user, faces.get(user.getId()))).toList();
    }

    /** For reviewers: one account. */
    @Transactional(readOnly = true)
    PlayerResponse player(UUID userId) {
        return users.findById(userId)
                .map(user -> toPlayer(user, pictures.faceOf(user)))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "user_not_found", "No such user."));
    }

    private static PlayerResponse toPlayer(UserAccount user, Face face) {
        return new PlayerResponse(
                user.getId(), user.getUsername(), user.getDisplayName(), face, user.isBanned(), user.getCreatedAt());
    }

    /** The zone under the name the JVM knows it by, so that what is stored can always be read back. */
    private static String knownZone(String name) {
        try {
            return ZoneId.of(name.strip()).getId();
        } catch (DateTimeException unknown) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_time_zone", "That is not a time zone we know.");
        }
    }

    static String cleanDisplayName(String name) {
        String cleaned = name.strip().replaceAll("\\s+", " ");
        return cleaned.length() > 40 ? cleaned.substring(0, 40).strip() : cleaned;
    }

    private UserAccount load(CurrentUser caller) {
        // A valid token for an account that is gone or on its way out: treat the caller as signed out.
        return users.findById(caller.userId())
                .filter(user -> !user.isDeletionRequested())
                .orElseThrow(() ->
                        new ApiException(HttpStatus.UNAUTHORIZED, "unauthenticated", "Sign in to continue."));
    }

    private static SessionResponse toResponse(AuthSession session, CurrentUser caller) {
        return new SessionResponse(
                session.getId(),
                session.getDeviceName(),
                session.getPlatform(),
                session.getAppVersion(),
                session.getCreatedAt(),
                session.getLastSeenAt(),
                session.getId().equals(caller.sessionId()));
    }

    private static ApiException usernameTaken() {
        return new ApiException(HttpStatus.CONFLICT, "username_taken", "That username is taken. Try another.");
    }
}

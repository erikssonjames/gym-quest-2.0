package com.heroweight.identity.session;

import com.heroweight.identity.config.IdentityProperties;
import com.heroweight.identity.config.Secrets;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.ClientContext;
import com.heroweight.platform.Ids;
import com.heroweight.platform.LogKeys;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opens, refreshes and ends auth sessions.
 *
 * <p>A refresh token is {@code <session id>.<secret>}. Only a hash of the secret is stored, and every
 * refresh replaces it. The token it replaces stays usable for a short grace period, because a phone
 * with poor reception can lose the reply to a refresh and has nothing but the old token to retry with.
 * An old token arriving after that period means it was copied, and ends the session.
 */
@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);

    /** A session together with the refresh token to hand to the client. The token cannot be read back later. */
    public record Issued(AuthSession session, String refreshToken) {}

    private final AuthSessionRepository sessions;
    private final IdentityProperties properties;
    private final Clock clock;

    SessionService(AuthSessionRepository sessions, IdentityProperties properties, Clock clock) {
        this.sessions = sessions;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public Issued open(UUID userId, String deviceName) {
        Instant now = clock.instant();
        String secret = Secrets.randomToken();
        AuthSession session = new AuthSession(
                Ids.newId(), userId, Secrets.sha256(secret), deviceName, now, now.plus(properties.refreshTokenTtl()));
        ClientContext client = ClientContext.current();
        session.seen(now, now.plus(properties.refreshTokenTtl()), client.platform(), client.appVersion());
        sessions.save(session);
        return new Issued(session, session.getId() + "." + secret);
    }

    /**
     * Exchanges a refresh token for the next one. Throws {@code invalid_refresh_token} when the token is
     * unknown, expired, revoked or reused; a reuse also ends the session, which is why this commits even
     * when it throws.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public Issued rotate(String refreshToken) {
        Presented presented = Presented.parse(refreshToken).orElseThrow(SessionService::invalid);
        AuthSession session = sessions.findForUpdate(presented.sessionId()).orElseThrow(SessionService::invalid);
        Instant now = clock.instant();
        if (!session.isActive(now)) {
            throw invalid();
        }

        String secret = Secrets.randomToken();
        String presentedHash = Secrets.sha256(presented.secret());
        if (Secrets.matches(presentedHash, session.getRefreshTokenHash())) {
            session.rotate(Secrets.sha256(secret), now);
        } else if (Secrets.matches(presentedHash, session.getPreviousRefreshTokenHash())) {
            if (session.getRotatedAt().plus(properties.refreshReuseGrace()).isBefore(now)) {
                session.revoke(now);
                log.atWarn()
                        .addKeyValue(LogKeys.SESSION_ID, session.getId())
                        .addKeyValue(LogKeys.USER_ID, session.getUserId())
                        .log("replaced refresh token used again; session revoked");
                throw invalid();
            }
            session.reissue(Secrets.sha256(secret));
        } else {
            throw invalid();
        }

        ClientContext client = ClientContext.current();
        session.seen(now, now.plus(properties.refreshTokenTtl()), client.platform(), client.appVersion());
        return new Issued(session, session.getId() + "." + secret);
    }

    /** Signs a device out, given its refresh token. A token that is not valid changes nothing. */
    @Transactional
    public void revokeByRefreshToken(String refreshToken) {
        Presented.parse(refreshToken).flatMap(presented -> sessions.findForUpdate(presented.sessionId())
                        .filter(session -> {
                            String hash = Secrets.sha256(presented.secret());
                            return Secrets.matches(hash, session.getRefreshTokenHash())
                                    || Secrets.matches(hash, session.getPreviousRefreshTokenHash());
                        }))
                .ifPresent(session -> session.revoke(clock.instant()));
    }

    /** Ends one of the user's sessions. Returns false when the user has no such active session. */
    @Transactional
    public boolean revoke(UUID userId, UUID sessionId) {
        Instant now = clock.instant();
        Optional<AuthSession> session = sessions.findForUpdate(sessionId)
                .filter(found -> found.getUserId().equals(userId) && found.isActive(now));
        session.ifPresent(found -> found.revoke(now));
        return session.isPresent();
    }

    @Transactional
    public void revokeAll(UUID userId) {
        revokeAllExcept(userId, null);
    }

    /** Signs the user out everywhere but on the device they are using. */
    @Transactional
    public void revokeAllExcept(UUID userId, UUID keepSessionId) {
        Instant now = clock.instant();
        for (AuthSession session : sessions.findByUserIdAndRevokedAtIsNull(userId)) {
            if (!session.getId().equals(keepSessionId)) {
                session.revoke(now);
            }
        }
    }

    /** The devices the user is signed in on, most recently used first. */
    @Transactional(readOnly = true)
    public List<AuthSession> active(UUID userId) {
        Instant now = clock.instant();
        return sessions.findByUserIdAndRevokedAtIsNull(userId).stream()
                .filter(session -> session.isActive(now))
                .sorted(Comparator.comparing(AuthSession::getLastSeenAt).reversed())
                .toList();
    }

    /** Removes sessions that expired or were revoked longer ago than the retention period. */
    @Transactional
    public int deleteEnded() {
        return sessions.deleteEndedBefore(clock.instant().minus(properties.sessionRetention()));
    }

    public static ApiException invalid() {
        return new ApiException(
                HttpStatus.UNAUTHORIZED, "invalid_refresh_token", "Your session has ended. Sign in again.");
    }

    private record Presented(UUID sessionId, String secret) {

        static Optional<Presented> parse(String refreshToken) {
            int dot = refreshToken == null ? -1 : refreshToken.indexOf('.');
            if (dot != 36 || refreshToken.length() > 128) {
                return Optional.empty();
            }
            try {
                return Optional.of(
                        new Presented(UUID.fromString(refreshToken.substring(0, dot)), refreshToken.substring(dot + 1)));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }
    }
}

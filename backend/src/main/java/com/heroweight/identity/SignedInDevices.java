package com.heroweight.identity;

import com.heroweight.identity.session.AuthSession;
import com.heroweight.identity.session.AuthSessionRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a module that reaches a device outside a request may ask: whether the device is still
 * signed in. A push goes to a phone, not to a request with a token, so whoever sends one asks
 * here first. A device that was signed out, from itself or from another one, gets nothing more.
 */
@Service
public class SignedInDevices {

    private final AuthSessionRepository sessions;
    private final Clock clock;

    SignedInDevices(AuthSessionRepository sessions, Clock clock) {
        this.sessions = sessions;
        this.clock = clock;
    }

    /** Which of these auth sessions are still signed in. */
    @Transactional(readOnly = true)
    public Set<UUID> among(Collection<UUID> sessionIds) {
        Instant now = clock.instant();
        return sessions.findAllById(sessionIds).stream()
                .filter(session -> session.isActive(now))
                .map(AuthSession::getId)
                .collect(Collectors.toSet());
    }
}

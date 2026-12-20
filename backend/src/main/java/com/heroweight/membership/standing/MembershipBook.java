package com.heroweight.membership.standing;

import com.heroweight.identity.UserDirectory;
import com.heroweight.membership.Tier;
import com.heroweight.membership.config.MembershipProperties;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Who has which tier of Plus, and until when. The answer is worked out from the dates each time it is asked for. */
@Service
public class MembershipBook {

    private static final Logger log = LoggerFactory.getLogger(MembershipBook.class);

    /** Further ahead than anybody means to give: a date past this is a slip of the finger. */
    private static final Duration LONGEST_GRANT = Duration.ofDays(3660);

    private final MembershipRepository memberships;
    private final UserDirectory users;
    private final MembershipProperties properties;
    private final IdLocks locks;
    private final Clock clock;

    MembershipBook(
            MembershipRepository memberships,
            UserDirectory users,
            MembershipProperties properties,
            IdLocks locks,
            Clock clock) {
        this.memberships = memberships;
        this.users = users;
        this.properties = properties;
        this.locks = locks;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Standing standingOf(UUID userId) {
        return memberships.findById(userId).map(this::standing).orElseGet(() -> Standing.without(properties.enabled()));
    }

    /** Resolve membership once per page of player faces. */
    @Transactional(readOnly = true)
    public Map<UUID, Tier> activeTiers(Collection<UUID> ids) {
        Map<UUID, Tier> result = new HashMap<>();
        for (Membership member : memberships.findAllById(ids)) {
            Standing status = standing(member);
            if (status.active()) {
                result.put(member.getId(), status.tier());
            }
        }
        return result;
    }

    /** For an admin: how this account stands. */
    @Transactional(readOnly = true)
    public Standing standingOfAccount(UUID userId) {
        requireAccount(userId);
        return standingOf(userId);
    }

    /** An admin gives this account a tier of Plus until then, in place of what was given before. */
    @Transactional
    public Standing grant(UUID admin, UUID userId, Tier tier, Instant until) {
        locks.lock(userId);
        requireAccount(userId);
        Instant now = clock.instant();
        if (!until.isAfter(now) || until.isAfter(now.plus(LONGEST_GRANT))) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "invalid_end", "Choose a day from now on, ten years ahead at most.");
        }
        Membership membership = memberships.findById(userId).orElseGet(() -> new Membership(userId));
        membership.grant(tier, until, admin, now);
        memberships.save(membership);
        log.atInfo()
                .addKeyValue("targetUserId", userId)
                .addKeyValue("tier", tier)
                .addKeyValue("until", until)
                .log("membership granted");
        return standing(membership);
    }

    /** An admin ends the Plus of this account now. Fine for an account that has none. */
    @Transactional
    public Standing end(UUID admin, UUID userId) {
        locks.lock(userId);
        requireAccount(userId);
        Instant now = clock.instant();
        memberships
                .findById(userId)
                .filter(membership -> now.isBefore(membership.until()))
                .ifPresent(membership -> {
                    membership.grant(membership.tier(), now, admin, now);
                    log.atInfo().addKeyValue("targetUserId", userId).log("membership ended by an admin");
                });
        return standingOf(userId);
    }

    @Transactional
    void eraseAllOf(UUID userId) {
        memberships.findById(userId).ifPresent(memberships::delete);
    }

    private Standing standing(Membership membership) {
        return Standing.at(clock.instant(), membership.tier(), membership.until(), properties.enabled());
    }

    private void requireAccount(UUID userId) {
        if (!users.exists(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "user_not_found", "No such user.");
        }
    }
}

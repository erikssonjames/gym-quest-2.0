package com.gymquest.identity;

import com.gymquest.identity.account.UserAccount;
import com.gymquest.identity.account.UserAccountRepository;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What other modules may know about a user: the public name, for modules that show one user's
 * data to somebody else (today the reviewers of the moderation queue), and the time zone, for
 * modules that count in the user's own days. It never gives out an email address.
 */
@Service
public class UserDirectory {

    private final UserAccountRepository accounts;

    UserDirectory(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    /** The usernames of these users, by id. A user who has not picked one yet, or is gone, is left out. */
    @Transactional(readOnly = true)
    public Map<UUID, String> usernamesOf(Collection<UUID> userIds) {
        return accounts.findAllById(userIds).stream()
                .filter(account -> account.getUsername() != null)
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getUsername));
    }

    /**
     * The time zone a user lives in, as their phone last named it. UTC for a user whose phone has
     * not said yet, and for one who is gone.
     */
    @Transactional(readOnly = true)
    public ZoneId timeZoneOf(UUID userId) {
        return accounts.findById(userId).map(UserAccount::getTimeZone).map(UserDirectory::zone).orElse(ZoneOffset.UTC);
    }

    /** A stored zone that this JVM no longer knows counts as none. */
    private static ZoneId zone(String id) {
        try {
            return ZoneId.of(id);
        } catch (DateTimeException unknown) {
            return ZoneOffset.UTC;
        }
    }

    /** Whether there is an account with this id. One that is waiting to be erased still counts. */
    @Transactional(readOnly = true)
    public boolean exists(UUID userId) {
        return accounts.existsById(userId);
    }
}

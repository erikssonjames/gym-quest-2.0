package com.heroweight.identity;

import com.heroweight.identity.account.ProfilePictures;
import com.heroweight.identity.account.UserAccount;
import com.heroweight.identity.account.UserAccountRepository;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What other modules may know about a user: the public name and the face that goes with it, for
 * modules that show one user's data to somebody else, whether the account is banned, for modules that show players to each
 * other, the time zone, for modules that count in the user's own days, and what the user weighs
 * when they chose to tell, for modules that show the user their own numbers. It never gives out
 * an email address.
 */
@Service
public class UserDirectory {

    private final UserAccountRepository accounts;
    private final ProfilePictures pictures;

    UserDirectory(UserAccountRepository accounts, ProfilePictures pictures) {
        this.accounts = accounts;
        this.pictures = pictures;
    }

    /** The usernames of these users, by id. A user who has not picked one yet, or is gone, is left out. */
    @Transactional(readOnly = true)
    public Map<UUID, String> usernamesOf(Collection<UUID> userIds) {
        return accounts.findAllById(userIds).stream()
                .filter(account -> account.getUsername() != null)
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getUsername));
    }

    /** What these users are shown by, by id. One who is gone is left out. */
    @Transactional(readOnly = true)
    public Map<UUID, Face> facesOf(Collection<UUID> userIds) {
        return pictures.facesOf(accounts.findAllById(userIds));
    }

    /**
     * The time zone a user lives in, as their phone last named it. UTC for a user whose phone has
     * not said yet, and for one who is gone.
     */
    @Transactional(readOnly = true)
    public ZoneId timeZoneOf(UUID userId) {
        return accounts.findById(userId).map(UserAccount::getTimeZone).map(UserDirectory::zone).orElse(ZoneOffset.UTC);
    }

    /**
     * What a user weighs, in kilograms, when they chose to tell. It is for showing the user their
     * own numbers, or for placing them in a class: never show the number itself to anybody else
     * ({@code docs/decisions/0035}).
     */
    @Transactional(readOnly = true)
    public Optional<BigDecimal> bodyweightOf(UUID userId) {
        return accounts.findById(userId).map(UserAccount::getBodyweightKg);
    }

    /** A user as other players find them. */
    public record Named(UUID id, String username) {}

    /**
     * The accounts whose username starts like this, in the order of their names. An account
     * without a username is not found, and neither is a banned one.
     */
    @Transactional(readOnly = true)
    public List<Named> findByUsername(String start, int limit) {
        if (!start.matches("[A-Za-z0-9_]{1,20}")) {
            // No username looks like that.
            return List.of();
        }
        return accounts
                .findByUsernameStartingWithOrderByUsername(start.toLowerCase(Locale.ROOT), Limit.of(limit * 2))
                .stream()
                .filter(account -> !account.isBanned())
                .limit(limit)
                .map(account -> new Named(account.getId(), account.getUsername()))
                .toList();
    }

    /** Which of these users are banned right now. A banned player is not shown to other players. */
    @Transactional(readOnly = true)
    public Set<UUID> bannedAmong(Collection<UUID> userIds) {
        return accounts.findAllById(userIds).stream()
                .filter(UserAccount::isBanned)
                .map(UserAccount::getId)
                .collect(Collectors.toSet());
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

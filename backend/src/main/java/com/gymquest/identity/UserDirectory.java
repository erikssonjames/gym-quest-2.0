package com.gymquest.identity;

import com.gymquest.identity.account.UserAccount;
import com.gymquest.identity.account.UserAccountRepository;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Who a user id belongs to, for modules that show one user's data to somebody else: today the
 * reviewer of held XP. It gives out the public name only, never an email address.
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
}

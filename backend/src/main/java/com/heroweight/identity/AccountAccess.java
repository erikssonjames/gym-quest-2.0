package com.heroweight.identity;

import com.heroweight.identity.account.UserAccountRepository;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bans an account and lets it back in. Moderation decides that; identity enforces it, because the
 * access token is where a request is let in or not. This is a call and not an event because
 * identity is the module every other one builds on, and cannot listen to any of them.
 *
 * <p>A banned account can still sign in. Its tokens say that it is banned, and with such a token
 * only the account's own pages and its sanctions answer. A token issued before the ban runs out
 * within minutes, like one issued before a role change.
 */
@Service
public class AccountAccess {

    private static final Logger log = LoggerFactory.getLogger(AccountAccess.class);

    private final UserAccountRepository accounts;
    private final Clock clock;

    AccountAccess(UserAccountRepository accounts, Clock clock) {
        this.accounts = accounts;
        this.clock = clock;
    }

    /** Bans the account. Doing it twice changes nothing, and neither does an account that is gone. */
    @Transactional
    public void ban(UUID userId) {
        accounts.findById(userId).ifPresent(account -> {
            if (account.ban(clock.instant())) {
                log.atInfo().addKeyValue("bannedUserId", userId).log("account banned");
            }
        });
    }

    /** Lets a banned account back in. */
    @Transactional
    public void unban(UUID userId) {
        accounts.findById(userId).ifPresent(account -> {
            if (account.unban(clock.instant())) {
                log.atInfo().addKeyValue("bannedUserId", userId).log("account ban lifted");
            }
        });
    }
}

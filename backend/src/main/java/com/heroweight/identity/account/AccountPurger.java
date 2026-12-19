package com.heroweight.identity.account;

import com.heroweight.identity.AccountPurged;
import com.heroweight.platform.LogKeys;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Erases accounts whose deletion grace period has run out. */
@Service
public class AccountPurger {

    private static final Logger log = LoggerFactory.getLogger(AccountPurger.class);

    private final UserAccountRepository users;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    AccountPurger(UserAccountRepository users, ApplicationEventPublisher events, Clock clock) {
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    /** Returns how many accounts were erased. Sessions, social logins, codes and roles go with the row. */
    @Transactional
    public int purgeDue() {
        List<UserAccount> due = users.findByPurgeAfterLessThanEqual(clock.instant());
        for (UserAccount user : due) {
            users.delete(user);
            events.publishEvent(new AccountPurged(user.getId()));
            log.atInfo().addKeyValue(LogKeys.USER_ID, user.getId()).log("account purged");
        }
        return due.size();
    }
}

package com.heroweight.membership.standing;

import com.heroweight.identity.AccountPurged;
import com.heroweight.platform.LogKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Erases the membership of an account that was purged. Hearing about the same account twice is
 * harmless, because the second time nothing is left.
 */
@Component
class MembershipErasure {

    private static final Logger log = LoggerFactory.getLogger(MembershipErasure.class);

    private final MembershipBook book;

    MembershipErasure(MembershipBook book) {
        this.book = book;
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        MDC.put(LogKeys.USER_ID, event.userId().toString());
        try {
            book.eraseAllOf(event.userId());
            log.info("membership erased");
        } finally {
            MDC.remove(LogKeys.USER_ID);
        }
    }
}

package com.gymquest.identity.account;

import com.gymquest.platform.jobs.JobLogContext;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Once a night: erases accounts whose deletion grace period is over, and removes expired email codes. */
@Component
class AccountCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(AccountCleanupJob.class);

    private final AccountPurger purger;
    private final EmailCodes emailCodes;

    AccountCleanupJob(AccountPurger purger, EmailCodes emailCodes) {
        this.purger = purger;
        this.emailCodes = emailCodes;
    }

    @Scheduled(cron = "${gymquest.identity.jobs.account-cleanup-cron:0 20 3 * * *}")
    @SchedulerLock(name = "account-cleanup")
    public void run() {
        try (var ignored = JobLogContext.open("account-cleanup")) {
            int purged = purger.purgeDue();
            int codes = emailCodes.deleteExpired();
            log.atInfo()
                    .addKeyValue("accountsPurged", purged)
                    .addKeyValue("emailCodesDeleted", codes)
                    .log("job completed");
        }
    }
}

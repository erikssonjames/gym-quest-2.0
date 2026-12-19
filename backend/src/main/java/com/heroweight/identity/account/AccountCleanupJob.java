package com.heroweight.identity.account;

import com.heroweight.platform.jobs.JobRunner;
import java.time.Duration;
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
    private final JobRunner jobs;

    AccountCleanupJob(AccountPurger purger, EmailCodes emailCodes, JobRunner jobs) {
        this.jobs = jobs;
        this.purger = purger;
        this.emailCodes = emailCodes;
    }

    @Scheduled(cron = "${heroweight.identity.jobs.account-cleanup-cron:0 20 3 * * *}")
    @SchedulerLock(name = "account-cleanup")
    public void run() {
        jobs.run("account-cleanup", Duration.ofDays(1), () -> {
            int purged = purger.purgeDue();
            int codes = emailCodes.deleteExpired();
            log.atInfo()
                    .addKeyValue("accountsPurged", purged)
                    .addKeyValue("emailCodesDeleted", codes)
                    .log("job completed");
        });
    }
}

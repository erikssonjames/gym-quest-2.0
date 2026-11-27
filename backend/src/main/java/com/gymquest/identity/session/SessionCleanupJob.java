package com.gymquest.identity.session;

import com.gymquest.platform.jobs.JobLogContext;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Once a night: removes auth sessions that ended (expired or revoked) longer ago than the retention period. */
@Component
class SessionCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(SessionCleanupJob.class);

    private final SessionService sessions;

    SessionCleanupJob(SessionService sessions) {
        this.sessions = sessions;
    }

    @Scheduled(cron = "${gymquest.identity.jobs.session-cleanup-cron:0 10 3 * * *}")
    @SchedulerLock(name = "session-cleanup")
    public void run() {
        try (var ignored = JobLogContext.open("session-cleanup")) {
            int deleted = sessions.deleteEnded();
            log.atInfo().addKeyValue("sessionsDeleted", deleted).log("job completed");
        }
    }
}

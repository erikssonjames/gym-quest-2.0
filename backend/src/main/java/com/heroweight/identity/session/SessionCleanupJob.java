package com.heroweight.identity.session;

import com.heroweight.platform.jobs.JobRunner;
import java.time.Duration;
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
    private final JobRunner jobs;

    SessionCleanupJob(SessionService sessions, JobRunner jobs) {
        this.jobs = jobs;
        this.sessions = sessions;
    }

    @Scheduled(cron = "${heroweight.identity.jobs.session-cleanup-cron:0 10 3 * * *}")
    @SchedulerLock(name = "session-cleanup")
    public void run() {
        jobs.run("session-cleanup", Duration.ofDays(1), () -> {
            int deleted = sessions.deleteEnded();
            log.atInfo().addKeyValue("sessionsDeleted", deleted).log("job completed");
        });
    }
}

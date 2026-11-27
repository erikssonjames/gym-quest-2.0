package com.gymquest.platform.jobs;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Does nothing but prove that scheduling, locking and job logging work.
 * Real jobs (session clean-up, health checks) follow this shape.
 */
@Component
class HeartbeatJob {

    private static final Logger log = LoggerFactory.getLogger(HeartbeatJob.class);

    @Scheduled(cron = "${gymquest.jobs.heartbeat-cron:0 */5 * * * *}")
    @SchedulerLock(name = "heartbeat", lockAtLeastFor = "PT5S")
    public void run() {
        try (var ignored = JobLogContext.open("heartbeat")) {
            log.info("job completed");
        }
    }
}

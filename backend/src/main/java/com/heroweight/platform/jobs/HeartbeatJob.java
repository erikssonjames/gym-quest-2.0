package com.heroweight.platform.jobs;

import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Does nothing but prove that scheduling, locking and job logging work. Its row in {@code job_run}
 * is what says the scheduler is alive: when it grows old, no job is running.
 */
@Component
class HeartbeatJob {

    private static final Logger log = LoggerFactory.getLogger(HeartbeatJob.class);

    private final JobRunner jobs;

    HeartbeatJob(JobRunner jobs) {
        this.jobs = jobs;
    }

    @Scheduled(cron = "${heroweight.jobs.heartbeat-cron:0 */5 * * * *}")
    @SchedulerLock(name = "heartbeat", lockAtLeastFor = "PT5S")
    public void run() {
        jobs.run("heartbeat", Duration.ofMinutes(5), () -> {
            log.info("job completed");
        });
    }
}

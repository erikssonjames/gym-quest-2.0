package com.heroweight.coach.draft;

import com.heroweight.platform.jobs.JobRunner;
import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Gives up on drafts that were being built when the service stopped, so that the player gets the
 * try back, and removes what was asked and proposed once it has been kept long enough.
 */
@Component
class CoachCleanUpJob {

    private static final Logger log = LoggerFactory.getLogger(CoachCleanUpJob.class);

    private final CoachDesk desk;
    private final JobRunner jobs;

    CoachCleanUpJob(CoachDesk desk, JobRunner jobs) {
        this.desk = desk;
        this.jobs = jobs;
    }

    @Scheduled(fixedDelayString = "${heroweight.coach.jobs.clean-up-delay:PT5M}")
    @SchedulerLock(name = "coach-clean-up")
    public void run() {
        jobs.run("coach-clean-up", Duration.ofMinutes(5), () -> {
            CoachDesk.CleanUp done = desk.cleanUp();
            if (done.lost() > 0 || done.textRemoved() > 0) {
                log.atInfo()
                        .addKeyValue("draftsLost", done.lost())
                        .addKeyValue("textRemoved", done.textRemoved())
                        .log("job completed");
            }
        });
    }
}

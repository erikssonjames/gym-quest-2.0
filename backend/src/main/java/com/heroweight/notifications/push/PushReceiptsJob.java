package com.heroweight.notifications.push;

import com.heroweight.platform.jobs.JobRunner;
import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Asks the push service, every few minutes, what became of the pushes sent a quarter of an hour
 * ago. That is where it says that a phone no longer takes pushes.
 */
@Component
class PushReceiptsJob {

    private static final Logger log = LoggerFactory.getLogger(PushReceiptsJob.class);

    private final PushDelivery delivery;
    private final JobRunner jobs;

    PushReceiptsJob(PushDelivery delivery, JobRunner jobs) {
        this.jobs = jobs;
        this.delivery = delivery;
    }

    @Scheduled(fixedDelayString = "${heroweight.notifications.jobs.push-receipts-delay:PT5M}")
    @SchedulerLock(name = "push-receipts")
    public void run() {
        jobs.run("push-receipts", Duration.ofMinutes(5), () -> {
            int checked = delivery.checkReceipts();
            if (checked > 0) {
                log.atInfo().addKeyValue("receiptsChecked", checked).log("job completed");
            }
        });
    }
}

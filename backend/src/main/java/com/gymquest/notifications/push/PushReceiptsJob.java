package com.gymquest.notifications.push;

import com.gymquest.platform.jobs.JobLogContext;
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

    PushReceiptsJob(PushDelivery delivery) {
        this.delivery = delivery;
    }

    @Scheduled(fixedDelayString = "${gymquest.notifications.jobs.push-receipts-delay:PT5M}")
    @SchedulerLock(name = "push-receipts")
    public void run() {
        try (var ignored = JobLogContext.open("push-receipts")) {
            int checked = delivery.checkReceipts();
            if (checked > 0) {
                log.atInfo().addKeyValue("receiptsChecked", checked).log("job completed");
            }
        }
    }
}

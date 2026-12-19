package com.heroweight.operations.checks;

import com.heroweight.platform.jobs.JobRunner;
import java.time.Duration;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Once an hour: runs the data health checks. What they find is kept, logged and alerted on, never repaired. */
@Component
class DataHealthJob {

    private static final Logger log = LoggerFactory.getLogger(DataHealthJob.class);

    private final CheckRunner checks;
    private final JobRunner jobs;

    DataHealthJob(CheckRunner checks, JobRunner jobs) {
        this.checks = checks;
        this.jobs = jobs;
    }

    @Scheduled(cron = "${heroweight.operations.jobs.data-health-cron:0 25 * * * *}")
    @SchedulerLock(name = "data-health")
    public void run() {
        jobs.run("data-health", Duration.ofHours(1), () -> {
            List<CheckResult> results = checks.runAll();
            log.atInfo()
                    .addKeyValue("checks", results.size())
                    .addKeyValue("failing", count(results, CheckResult.Status.FAILING))
                    .addKeyValue("errors", count(results, CheckResult.Status.ERROR))
                    .log("job completed");
        });
    }

    private static long count(List<CheckResult> results, CheckResult.Status status) {
        return results.stream().filter(result -> result.status() == status).count();
    }
}

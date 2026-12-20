package com.heroweight.recap.weekly;

import com.heroweight.platform.LogKeys;
import com.heroweight.platform.jobs.JobRunner;
import java.time.Duration;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Writes the weekly reports that are due. Each is written on its own: one that fails is logged, put
 * off and tried again, and the others are written all the same.
 */
@Component
public class WeeklyReportJob {

    private static final Logger log = LoggerFactory.getLogger(WeeklyReportJob.class);

    private final WeeklyReports reports;
    private final JobRunner jobs;

    WeeklyReportJob(WeeklyReports reports, JobRunner jobs) {
        this.reports = reports;
        this.jobs = jobs;
    }

    @Scheduled(fixedDelayString = "${heroweight.recap.jobs.weekly-reports-delay:PT1M}")
    @SchedulerLock(name = "weekly-reports")
    public void run() {
        jobs.run("weekly-reports", Duration.ofMinutes(1), () -> {
            List<WeeklyReportRepository.Due> due = reports.due();
            due.forEach(this::write);
            if (!due.isEmpty()) {
                log.atInfo().addKeyValue("reports", due.size()).log("job completed");
            }
        });
    }

    private void write(WeeklyReportRepository.Due due) {
        MDC.put(LogKeys.USER_ID, due.userId().toString());
        try {
            reports.write(due);
        } catch (RuntimeException e) {
            log.atError()
                    .addKeyValue("reportId", due.id())
                    .setCause(e)
                    .log("weekly report could not be written");
            reports.postpone(due);
        } finally {
            MDC.remove(LogKeys.USER_ID);
        }
    }
}

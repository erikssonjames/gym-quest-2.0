package com.heroweight.media.video;

import com.heroweight.platform.jobs.JobRunner;
import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The two jobs videos need. One checks uploaded videos whose check did not start or did not
 * finish when the upload ended, every few seconds. The other removes, once an hour, the videos
 * whose time is up: uploads that were given up, videos nothing was made of, and rejected ones
 * that were kept long enough.
 */
@Component
class VideoJobs {

    private static final Logger log = LoggerFactory.getLogger(VideoJobs.class);

    private final VideoChecks checks;
    private final Videos videos;
    private final JobRunner jobs;

    VideoJobs(VideoChecks checks, Videos videos, JobRunner jobs) {
        this.jobs = jobs;
        this.checks = checks;
        this.videos = videos;
    }

    @Scheduled(fixedDelayString = "${heroweight.media.jobs.video-check-delay:PT15S}")
    @SchedulerLock(name = "video-check")
    public void check() {
        jobs.run("video-check", Duration.ofSeconds(15), () -> {
            int checked = checks.checkWaiting();
            if (checked > 0) {
                log.atInfo().addKeyValue("videosChecked", checked).log("job completed");
            }
        });
    }

    @Scheduled(cron = "${heroweight.media.jobs.video-cleanup-cron:0 10 * * * *}")
    @SchedulerLock(name = "video-cleanup")
    public void cleanUp() {
        jobs.run("video-cleanup", Duration.ofHours(1), () -> {
            int removed = videos.removeDue();
            log.atInfo().addKeyValue("videosRemoved", removed).log("job completed");
        });
    }
}

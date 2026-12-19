package com.heroweight.training.workout;

import com.heroweight.platform.jobs.JobRunner;
import java.time.Duration;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Once a night: removes workouts that were started and then left unfinished for longer than the retention period. */
@Component
class AbandonedWorkoutJob {

    private static final Logger log = LoggerFactory.getLogger(AbandonedWorkoutJob.class);

    private final WorkoutService workouts;
    private final JobRunner jobs;

    AbandonedWorkoutJob(WorkoutService workouts, JobRunner jobs) {
        this.jobs = jobs;
        this.workouts = workouts;
    }

    @Scheduled(cron = "${heroweight.training.jobs.abandoned-workout-cron:0 40 3 * * *}")
    @SchedulerLock(name = "abandoned-workout-cleanup")
    public void run() {
        jobs.run("abandoned-workout-cleanup", Duration.ofDays(1), () -> {
            int removed = workouts.removeAbandoned();
            log.atInfo().addKeyValue("workoutsRemoved", removed).log("job completed");
        });
    }
}

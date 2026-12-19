package com.heroweight.platform.jobs;

import com.heroweight.platform.HeroWeightProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Hands events whose listener failed to that listener again. Without it such an event would wait
 * for the next restart, and a workout whose payout failed once would stay unpaid until then.
 *
 * <p>An event counts as failed when its listener threw, or when it was not finished within the
 * {@code spring.modulith.events.staleness} times (the service stopped half-way). It is tried again
 * once it is older than {@code retry-after}, and every time the job runs after that, until it is
 * older than {@code give-up-after}. From then on it is left in {@code event_publication} for a
 * person to look at: a listener that still fails after a day will not be fixed by another try.
 */
@Component
public class FailedEventsJob {

    private static final Logger log = LoggerFactory.getLogger(FailedEventsJob.class);

    private final FailedEventPublications publications;
    private final HeroWeightProperties.Events settings;
    private final Clock clock;
    private final JobRunner jobs;

    FailedEventsJob(FailedEventPublications publications, HeroWeightProperties properties, Clock clock, JobRunner jobs) {
        this.jobs = jobs;
        this.publications = publications;
        this.settings = properties.events();
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${heroweight.jobs.failed-events-delay:PT1M}")
    @SchedulerLock(name = "failed-events")
    public void run() {
        jobs.run("failed-events", Duration.ofMinutes(1), () -> {
            Instant oldest = clock.instant().minus(settings.giveUpAfter());
            publications.resubmit(ResubmissionOptions.defaults()
                    .withMinAge(settings.retryAfter())
                    .withFilter(publication -> publication.getPublicationDate().isAfter(oldest)));
            log.debug("job completed");
        });
    }
}

package com.heroweight.recap.weekly;

import com.heroweight.identity.AccountPurged;
import com.heroweight.integrity.Logging;
import com.heroweight.integrity.WorkoutAssessed;
import com.heroweight.integrity.WorkoutReinstated;
import com.heroweight.integrity.WorkoutReviewed;
import com.heroweight.integrity.WorkoutRevoked;
import com.heroweight.platform.LogKeys;
import com.heroweight.training.WorkoutDeleted;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * What the weekly reports do when other modules report something. An assessed workout gives its week a
 * report, also one that is held: it may be let through. Whatever makes a workout start or stop
 * counting later has the reports it is in written again. Hearing any of it twice does the same again.
 */
@Component
class WeeklyReportEvents {

    private static final Logger log = LoggerFactory.getLogger(WeeklyReportEvents.class);

    private final WeeklyReports reports;

    WeeklyReportEvents(WeeklyReports reports) {
        this.reports = reports;
    }

    @ApplicationModuleListener
    void on(WorkoutAssessed event) {
        if (event.logging() != Logging.TOO_LATE) {
            as(event.userId(), () -> reports.trained(event.userId(), event.occurredAt()));
        }
    }

    @ApplicationModuleListener
    void on(WorkoutReviewed event) {
        as(event.userId(), () -> reports.changed(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(WorkoutRevoked event) {
        as(event.userId(), () -> reports.changed(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(WorkoutReinstated event) {
        as(event.userId(), () -> reports.changed(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(WorkoutDeleted event) {
        as(event.userId(), () -> reports.changed(event.userId(), event.workoutId()));
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        as(event.userId(), () -> {
            reports.eraseAllOf(event.userId());
            log.info("weekly reports erased");
        });
    }

    /** Runs the handling of an event with the user it is about in the log keys. */
    private static void as(UUID userId, Runnable handling) {
        MDC.put(LogKeys.USER_ID, userId.toString());
        try {
            handling.run();
        } finally {
            MDC.remove(LogKeys.USER_ID);
        }
    }
}

package com.heroweight.training.erasure;

import com.heroweight.identity.AccountPurged;
import com.heroweight.platform.LogKeys;
import com.heroweight.training.plan.WorkoutPlanService;
import com.heroweight.training.workout.WorkoutService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Erases what training holds for an account that was purged: its workouts, their sets and its
 * plans. Hearing about the same account twice is harmless, because the second time nothing is left.
 */
@Component
class AccountErasure {

    private static final Logger log = LoggerFactory.getLogger(AccountErasure.class);

    private final WorkoutService workouts;
    private final WorkoutPlanService plans;

    AccountErasure(WorkoutService workouts, WorkoutPlanService plans) {
        this.workouts = workouts;
        this.plans = plans;
    }

    @ApplicationModuleListener
    void on(AccountPurged event) {
        MDC.put(LogKeys.USER_ID, event.userId().toString());
        try {
            workouts.eraseAllOf(event.userId());
            plans.eraseAllOf(event.userId());
            log.info("training data erased");
        } finally {
            MDC.remove(LogKeys.USER_ID);
        }
    }
}

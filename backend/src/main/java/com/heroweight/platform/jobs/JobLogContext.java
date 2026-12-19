package com.heroweight.platform.jobs;

import com.heroweight.platform.LogKeys;
import java.util.UUID;
import org.slf4j.MDC;

/**
 * Tags the log lines of one job run with the job's name and a run id. {@link JobRunner} does this
 * for a scheduled job; use it directly, in try-with-resources, only around work on a schedule
 * that is not a job of its own.
 */
public final class JobLogContext implements AutoCloseable {

    private JobLogContext() {}

    public static JobLogContext open(String jobName) {
        MDC.put(LogKeys.JOB_NAME, jobName);
        MDC.put(LogKeys.JOB_RUN_ID, UUID.randomUUID().toString());
        return new JobLogContext();
    }

    @Override
    public void close() {
        MDC.remove(LogKeys.JOB_NAME);
        MDC.remove(LogKeys.JOB_RUN_ID);
    }
}

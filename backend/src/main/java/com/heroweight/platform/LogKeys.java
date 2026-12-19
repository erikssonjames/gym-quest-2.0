package com.heroweight.platform;

/**
 * Keys every log line is tagged with, so one user's session can be followed across requests and jobs.
 * Any new entry point (a filter, a job, an event handler) sets the ones it knows.
 */
public final class LogKeys {

    /** One HTTP request. */
    public static final String REQUEST_ID = "requestId";

    /** One launch of the mobile app. */
    public static final String CLIENT_SESSION_ID = "clientSessionId";

    /** The auth session (one signed-in device). */
    public static final String SESSION_ID = "sessionId";

    /** The signed-in user. */
    public static final String USER_ID = "userId";

    public static final String APP_VERSION = "appVersion";
    public static final String PLATFORM = "platform";

    public static final String JOB_NAME = "jobName";
    public static final String JOB_RUN_ID = "jobRunId";

    /** The data health check a line is about. */
    public static final String CHECK_NAME = "checkName";

    private LogKeys() {}
}

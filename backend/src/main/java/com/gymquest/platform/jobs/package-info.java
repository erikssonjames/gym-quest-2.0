/**
 * Scheduled-job plumbing. Other modules run the body of their own jobs through
 * {@link com.gymquest.platform.jobs.JobRunner}, which tags the log lines and writes down how the
 * run went.
 */
@org.springframework.modulith.NamedInterface("jobs")
package com.gymquest.platform.jobs;

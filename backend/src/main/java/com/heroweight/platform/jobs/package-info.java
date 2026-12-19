/**
 * Scheduled-job plumbing. Other modules run the body of their own jobs through
 * {@link com.heroweight.platform.jobs.JobRunner}, which tags the log lines and writes down how the
 * run went.
 */
@org.springframework.modulith.NamedInterface("jobs")
package com.heroweight.platform.jobs;

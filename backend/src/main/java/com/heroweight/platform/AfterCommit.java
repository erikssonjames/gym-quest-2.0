package com.heroweight.platform;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Runs slow, best-effort work (sending an email) once the current transaction has committed, off the
 * request thread. The work keeps the request's log keys. A failure is logged and goes no further.
 */
public final class AfterCommit {

    private static final Logger log = LoggerFactory.getLogger(AfterCommit.class);

    private AfterCommit() {}

    public static void run(String description, Runnable task) {
        Map<String, String> logContext = MDC.getCopyOfContextMap();
        Runnable start = () -> Thread.startVirtualThread(() -> {
            if (logContext != null) {
                MDC.setContextMap(logContext);
            }
            try {
                task.run();
            } catch (RuntimeException e) {
                log.error("{} failed", description, e);
            } finally {
                MDC.clear();
            }
        });

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    start.run();
                }
            });
        } else {
            start.run();
        }
    }
}

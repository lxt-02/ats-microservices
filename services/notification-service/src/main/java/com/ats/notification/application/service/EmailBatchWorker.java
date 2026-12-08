package com.ats.notification.application.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/** Background delivery of batches (UC-02.14, UC-02.17) and the BRULE-15 retry loop. */
@Component
public class EmailBatchWorker {

    private static final int RETRY_BATCH = 50;

    private final EmailDispatcher dispatcher;

    public EmailBatchWorker(EmailDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Async
    public void deliverAll(List<EmailDispatcher.Queued> emails) {
        emails.stream().filter(EmailDispatcher.Queued::pending).forEach(dispatcher::deliver);
    }

    @Scheduled(cron = "${ats.notification.retry-cron:0 * * * * *}")
    public void retryDue() {
        while (dispatcher.retryDue(RETRY_BATCH) == RETRY_BATCH) {
            // keep going while full batches come back
        }
    }
}

package com.ats.notification.application.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;

/** Delivers batches of emails in the background, so the request that queued them returns at once. */
@Component
public class EmailBatchWorker {

    private final EmailDispatcher dispatcher;

    public EmailBatchWorker(EmailDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @Async
    public void deliverAll(List<EmailDispatcher.Queued> emails) {
        emails.stream().filter(EmailDispatcher.Queued::pending).forEach(dispatcher::deliver);
    }
}

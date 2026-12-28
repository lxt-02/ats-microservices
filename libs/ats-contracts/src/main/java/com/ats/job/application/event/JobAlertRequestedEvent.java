package com.ats.job.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** Somebody wants job alerts and must confirm the email address. */
public record JobAlertRequestedEvent(Long alertId) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "job-alert-" + alertId;
    }
}

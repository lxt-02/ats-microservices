package com.ats.job.application.event;

import com.ats.shared.messaging.IntegrationEvent;

import java.util.List;

/** Jobs were published that a subscriber wants to hear about. */
public record JobAlertDueEvent(Long alertId, List<Long> jobIds) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "job-alert-" + alertId;
    }
}

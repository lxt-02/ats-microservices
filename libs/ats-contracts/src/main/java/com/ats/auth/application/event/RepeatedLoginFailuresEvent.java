package com.ats.auth.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** NFR-SEC-03: many failed logins from one address, perhaps somebody guessing passwords. */
public record RepeatedLoginFailuresEvent(String ipAddress, int failures, int minutes) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "login-" + ipAddress;
    }
}

package com.ats.notification.application.command;

import java.util.List;

/** UC-02.17: {@code decision} is REJECTION or PROGRESSION; {@code message} is added to progression emails. */
public record DecisionEmailCommand(List<Long> applicationIds, String decision, String message) {
}

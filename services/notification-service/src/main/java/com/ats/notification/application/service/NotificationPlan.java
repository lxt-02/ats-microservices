package com.ats.notification.application.service;

import com.ats.notification.domain.valueobject.UserNotification;

import java.util.List;

/** What an event leads to: emails and notifications in the portal. */
public record NotificationPlan(List<EmailRequest> emails, List<UserNotification> notifications) {

    static final NotificationPlan NOTHING = new NotificationPlan(List.of(), List.of());

    static NotificationPlan emails(List<EmailRequest> emails) {
        return new NotificationPlan(emails, List.of());
    }

    static NotificationPlan email(EmailRequest email) {
        return emails(List.of(email));
    }
}

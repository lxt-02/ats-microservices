package com.ats.notification.application.service;

import com.ats.notification.domain.repository.UserNotificationRepository;
import com.ats.notification.domain.valueobject.UserNotification;
import com.ats.shared.security.Roles;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * NFR-QA-02: admins are told in the portal that emails could not be delivered. One notification until it is read, so
 * that a broken mail server does not fill the list.
 */
@Component
public class FailedEmailAlert {

    private static final Logger log = LoggerFactory.getLogger(FailedEmailAlert.class);
    private static final String TYPE = "EMAIL_FAILED";

    private final UserAccountContract users;
    private final UserNotificationRepository notifications;
    private final Clock clock;

    public FailedEmailAlert(UserAccountContract users, UserNotificationRepository notifications, Clock clock) {
        this.users = users;
        this.notifications = notifications;
        this.clock = clock;
    }

    void raise() {
        try {
            for (UserResponse admin : users.findActiveByRole(Roles.ADMIN)) {
                if (!notifications.existsUnread(admin.id(), TYPE)) {
                    notifications.save(new UserNotification(null, admin.id(), TYPE, "Emails could not be delivered",
                            "At least one email failed after all its attempts. The email log shows which ones.",
                            "/admin/emails", null, clock.instant(), null));
                }
            }
        } catch (RuntimeException ex) {
            log.error("Could not tell the admins about failed emails", ex);
        }
    }
}

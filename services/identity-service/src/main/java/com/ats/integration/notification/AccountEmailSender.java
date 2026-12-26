package com.ats.integration.notification;

import com.ats.auth.application.contract.AccountEmail;
import com.ats.auth.application.event.EmailVerificationRequestedEvent;
import com.ats.auth.application.event.PasswordResetRequestedEvent;
import com.ats.shared.web.InternalApiClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Asks notification-service for the password reset (UC-01.10) and email verification (UC-01.7) emails, in the
 * background: the answer to the user takes the same time whether or not the address is known. When it fails, the user
 * asks for a new link.
 */
@Component
public class AccountEmailSender {

    private static final Logger log = LoggerFactory.getLogger(AccountEmailSender.class);

    private final InternalApiClient notificationApi;

    public AccountEmailSender(InternalApiClient notificationApi) {
        this.notificationApi = notificationApi;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(PasswordResetRequestedEvent event) {
        send(new AccountEmail("PASSWORD_RESET", event.email(), event.fullName(), event.rawToken(),
                event.expiresAt()));
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(EmailVerificationRequestedEvent event) {
        send(new AccountEmail("EMAIL_VERIFICATION", event.email(), event.fullName(), event.rawToken(),
                event.expiresAt()));
    }

    private void send(AccountEmail email) {
        try {
            notificationApi.post(email, Void.class, "/internal/account-emails");
        } catch (RuntimeException ex) {
            log.error("Could not ask for the {} email", email.type(), ex);
        }
    }
}

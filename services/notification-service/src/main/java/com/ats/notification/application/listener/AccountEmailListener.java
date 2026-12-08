package com.ats.notification.application.listener;

import com.ats.auth.application.event.EmailVerificationRequestedEvent;
import com.ats.auth.application.event.PasswordResetRequestedEvent;
import com.ats.notification.application.service.EmailComposer;
import com.ats.notification.application.service.EmailDispatcher;
import com.ats.notification.domain.enums.EmailType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Password reset (UC-01.10) and email verification (UC-01.7) links, sent after commit. */
@Component
public class AccountEmailListener {

    private static final Logger log = LoggerFactory.getLogger(AccountEmailListener.class);

    private final EmailComposer composer;
    private final EmailDispatcher dispatcher;

    public AccountEmailListener(EmailComposer composer, EmailDispatcher dispatcher) {
        this.composer = composer;
        this.dispatcher = dispatcher;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(PasswordResetRequestedEvent event) {
        send(composer.accountLink(EmailType.PASSWORD_RESET, event.email(), event.fullName(), event.rawToken(),
                event.expiresAt()));
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(EmailVerificationRequestedEvent event) {
        send(composer.accountLink(EmailType.EMAIL_VERIFICATION, event.email(), event.fullName(), event.rawToken(),
                event.expiresAt()));
    }

    private void send(com.ats.notification.application.service.EmailRequest request) {
        try {
            dispatcher.send(request);
        } catch (RuntimeException ex) {
            log.error("Could not send the {} email", request.type(), ex);
        }
    }
}

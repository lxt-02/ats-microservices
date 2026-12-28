package com.ats.notification.api.controller;

import com.ats.auth.application.contract.AccountEmail;
import com.ats.notification.application.service.EmailBatchWorker;
import com.ats.notification.application.service.EmailComposer;
import com.ats.notification.application.service.EmailDispatcher;
import com.ats.notification.domain.enums.EmailType;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** For identity-service: password reset and email verification links. Guarded by the internal token. */
@RestController
@RequestMapping("/internal/account-emails")
public class InternalAccountEmailController {

    private final EmailComposer composer;
    private final EmailDispatcher dispatcher;
    private final EmailBatchWorker worker;

    public InternalAccountEmailController(EmailComposer composer, EmailDispatcher dispatcher,
                                          EmailBatchWorker worker) {
        this.composer = composer;
        this.dispatcher = dispatcher;
        this.worker = worker;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void send(@RequestBody AccountEmail email) {
        EmailType type = EmailType.valueOf(email.type());
        if (type != EmailType.PASSWORD_RESET && type != EmailType.EMAIL_VERIFICATION) {
            throw new IllegalArgumentException("Not an account email: " + type);
        }
        worker.deliverAll(List.of(dispatcher.queue(composer.accountLink(type, email.email(), email.fullName(),
                email.linkToken(), email.expiresAt()))));
    }
}

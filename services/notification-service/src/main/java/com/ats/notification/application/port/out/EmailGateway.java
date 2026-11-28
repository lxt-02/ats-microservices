package com.ats.notification.application.port.out;

/** Sends one email (SMTP today). Throws on any delivery error; the caller records it and retries. */
public interface EmailGateway {

    void send(OutgoingEmail email);
}

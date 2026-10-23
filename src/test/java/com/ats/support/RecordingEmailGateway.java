package com.ats.support;

import com.ats.notification.application.port.out.EmailGateway;
import com.ats.notification.application.port.out.OutgoingEmail;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/** Replaces SMTP in tests: keeps every email; recipients listed in {@link #failFor} fail. */
@Component
@Primary
public class RecordingEmailGateway implements EmailGateway {

    private final List<OutgoingEmail> sent = new CopyOnWriteArrayList<>();
    private final List<String> failFor = new CopyOnWriteArrayList<>();

    @Override
    public void send(OutgoingEmail email) {
        if (failFor.contains(email.to())) {
            throw new IllegalStateException("SMTP 550 mailbox unavailable");
        }
        sent.add(email);
    }

    public void failFor(String recipient) {
        failFor.add(recipient);
    }

    public List<OutgoingEmail> to(String recipient) {
        return sent.stream().filter(email -> email.to().equalsIgnoreCase(recipient)).toList();
    }

    /** Waits (emails are sent in the background) for an email matching the condition. */
    public OutgoingEmail await(Predicate<OutgoingEmail> condition) {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(deadline)) {
            for (OutgoingEmail email : sent) {
                if (condition.test(email)) {
                    return email;
                }
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new AssertionError("Expected email was not sent. Sent: " + sent.stream()
                .map(email -> email.to() + " / " + email.subject()).toList());
    }
}

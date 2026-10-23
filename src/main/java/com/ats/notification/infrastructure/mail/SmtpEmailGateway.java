package com.ats.notification.infrastructure.mail;

import com.ats.notification.application.port.out.EmailGateway;
import com.ats.notification.application.port.out.OutgoingEmail;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

/** Sends through the SMTP server configured with {@code spring.mail.*} (HTML + plain text, attachments). */
@Component
public class SmtpEmailGateway implements EmailGateway {

    private final ObjectProvider<JavaMailSender> mailSender;

    public SmtpEmailGateway(ObjectProvider<JavaMailSender> mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void send(OutgoingEmail email) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("SMTP is not configured (spring.mail.host)");
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, !email.attachments().isEmpty()
                    || email.text() != null, StandardCharsets.UTF_8.name());
            helper.setFrom(email.fromAddress(), email.fromName());
            helper.setTo(email.to());
            helper.setSubject(email.subject());
            helper.setText(email.text() == null ? "" : email.text(), email.html());
            for (OutgoingEmail.Attachment attachment : email.attachments()) {
                helper.addAttachment(attachment.fileName(), new ByteArrayResource(attachment.content()),
                        attachment.contentType());
            }
            sender.send(message);
        } catch (MessagingException | UnsupportedEncodingException ex) {
            throw new IllegalStateException("Could not build the email: " + ex.getMessage(), ex);
        }
    }
}

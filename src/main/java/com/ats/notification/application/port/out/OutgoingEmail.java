package com.ats.notification.application.port.out;

import java.util.List;

public record OutgoingEmail(String fromAddress, String fromName, String to, String subject, String html,
                            String text, List<Attachment> attachments) {

    public record Attachment(String fileName, String contentType, byte[] content) {
    }
}

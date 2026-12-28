package com.ats.notification.application.service;

import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.valueobject.AttachmentRef;

import java.util.List;
import java.util.Map;

/** An email to render from its template and send. {@code eventId}: the event that asked for it, if any. */
public record EmailRequest(EmailType type, String recipient, Map<String, String> variables, Long applicationId,
                           Long interviewId, List<AttachmentRef> attachments, String actor, String eventId) {

    public EmailRequest(EmailType type, String recipient, Map<String, String> variables, Long applicationId,
                        Long interviewId, List<AttachmentRef> attachments, String actor) {
        this(type, recipient, variables, applicationId, interviewId, attachments, actor, null);
    }

    public EmailRequest forEvent(String id) {
        return new EmailRequest(type, recipient, variables, applicationId, interviewId, attachments, actor, id);
    }
}

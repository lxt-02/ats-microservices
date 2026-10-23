package com.ats.notification.application.service;

import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.valueobject.AttachmentRef;

import java.util.List;
import java.util.Map;

/** An email to render from its template and send. */
public record EmailRequest(EmailType type, String recipient, Map<String, String> variables, Long applicationId,
                           Long interviewId, List<AttachmentRef> attachments, String actor) {
}

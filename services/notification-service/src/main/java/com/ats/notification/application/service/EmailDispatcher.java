package com.ats.notification.application.service;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.CvFile;
import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.TemplateFile;
import com.ats.notification.application.port.out.EmailGateway;
import com.ats.notification.application.port.out.OutgoingEmail;
import com.ats.notification.domain.aggregate.EmailLog;
import com.ats.notification.domain.aggregate.EmailTemplate;
import com.ats.notification.domain.enums.EmailStatus;
import com.ats.notification.domain.repository.EmailLogRepository;
import com.ats.notification.domain.repository.EmailTemplateRepository;
import com.ats.notification.domain.service.TemplateRenderer;
import com.ats.notification.domain.valueobject.AttachmentRef;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Renders an email from its template, records it (BRULE-07) and delivers it, retrying failures (BRULE-15).
 * Sensitive emails (one-time links) are stored with the links removed and sent once.
 */
@Service
public class EmailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EmailDispatcher.class);
    private static final String LINK_REMOVED = "[link removed]";

    private final EmailTemplateRepository templateRepository;
    private final EmailLogRepository logRepository;
    private final EmailGateway gateway;
    private final ApplicationDirectory applications;
    private final InterviewDirectory interviews;
    private final NotificationSettings settings;
    private final Clock clock;

    public EmailDispatcher(EmailTemplateRepository templateRepository, EmailLogRepository logRepository,
                           EmailGateway gateway, ApplicationDirectory applications, InterviewDirectory interviews,
                           NotificationSettings settings, Clock clock) {
        this.templateRepository = templateRepository;
        this.logRepository = logRepository;
        this.gateway = gateway;
        this.applications = applications;
        this.interviews = interviews;
        this.settings = settings;
        this.clock = clock;
    }

    /** An email recorded and ready to deliver; {@code body} is the full body (may differ from the stored one). */
    public record Queued(EmailLog log, String body) {

        public boolean pending() {
            return log.getStatus() == EmailStatus.PENDING;
        }
    }

    /** Renders and records the email (PENDING, or SKIPPED with the reason). */
    public Queued queue(EmailRequest request) {
        Optional<EmailTemplate> template = templateRepository.findByType(request.type());
        Map<String, String> variables = new HashMap<>(request.variables());
        variables.putIfAbsent("companyName", settings.getCompanyName());
        variables.putIfAbsent("careerSiteUrl", settings.getCareerSiteUrl());
        int version = template.map(EmailTemplate::getVersion).orElse(0);
        String subject = template.map(t -> TemplateRenderer.render(t.getSubject(), variables, false)).orElse("");
        String body = template.map(t -> TemplateRenderer.render(t.getBodyHtml(), variables, true)).orElse("");
        String stored = body;
        if (request.type().isSensitive()) {
            Map<String, String> redacted = new HashMap<>(variables);
            redacted.replaceAll((key, value) -> key.endsWith("Url") ? LINK_REMOVED : value);
            stored = template.map(t -> TemplateRenderer.render(t.getBodyHtml(), redacted, true)).orElse("");
        }

        String skipReason = null;
        if (template.isEmpty() || !template.get().isActive()) {
            skipReason = "Template " + request.type() + " is switched off";
        } else if (request.recipient() == null || request.recipient().isBlank()) {
            skipReason = "No recipient address";
        } else if (!settings.isEnabled()) {
            skipReason = "Email sending is disabled (ats.notification.enabled=false)";
            log.info("Email not sent (sending disabled): {} to {} - {}", request.type(), request.recipient(), subject);
        }
        EmailLog entry = skipReason == null
                ? EmailLog.queue(request.type(), version, request.recipient(), subject, stored,
                request.applicationId(), request.interviewId(), request.attachments(), request.actor(), clock.instant())
                : EmailLog.skipped(request.type(), version, request.recipient(), subject, stored,
                request.applicationId(), request.interviewId(), skipReason, request.actor(), clock.instant());
        return new Queued(logRepository.save(entry), body);
    }

    /** Queue and deliver now (in the caller's thread). Returns the log id. */
    public Long send(EmailRequest request) {
        Queued queued = queue(request);
        if (queued.pending()) {
            deliver(queued);
        }
        return queued.log().getId();
    }

    public void deliver(Queued queued) {
        EmailLog entry = queued.log();
        try {
            gateway.send(new OutgoingEmail(settings.getFromAddress(), settings.getFromName(), entry.getRecipient(),
                    entry.getSubject(), queued.body(), TemplateRenderer.toPlainText(queued.body()),
                    attachments(entry)));
            entry.markSent(clock.instant());
        } catch (RuntimeException ex) {
            log.warn("Email {} ({}) to {} failed (attempt {}): {}", entry.getId(), entry.getType(),
                    entry.getRecipient(), entry.getAttempts() + 1, ex.getMessage());
            entry.markFailed(ex.getMessage(), clock.instant());
        }
        logRepository.save(entry);
    }

    /** BRULE-15: pending emails whose retry time has come. */
    public int retryDue(int limit) {
        List<EmailLog> due = logRepository.findDue(clock.instant(), limit);
        for (EmailLog entry : due) {
            deliver(new Queued(entry, entry.getBodyHtml()));
        }
        return due.size();
    }

    private List<OutgoingEmail.Attachment> attachments(EmailLog entry) {
        List<OutgoingEmail.Attachment> files = new ArrayList<>();
        for (AttachmentRef ref : entry.getAttachments()) {
            switch (ref.kind()) {
                case CV -> applications.loadCv(ref.id()).ifPresent((CvFile cv) ->
                        files.add(new OutgoingEmail.Attachment(cv.fileName(), cv.contentType(), cv.content())));
                case INTERVIEW_TEMPLATE -> interviews.loadTemplate(ref.id()).ifPresent((TemplateFile file) ->
                        files.add(new OutgoingEmail.Attachment(file.fileName(), TemplateFile.CONTENT_TYPE,
                                file.content())));
            }
        }
        return files;
    }
}

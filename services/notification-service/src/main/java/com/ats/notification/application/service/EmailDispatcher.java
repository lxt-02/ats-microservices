package com.ats.notification.application.service;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.CvFile;
import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.contract.TemplateFile;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Renders an email from its template, records it (BRULE-07) and delivers it, retrying failures (BRULE-15).
 * One-time links and salaries are not stored: the copy in the log has them removed.
 */
@Service
public class EmailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EmailDispatcher.class);
    private static final String REMOVED = "[removed]";

    /** Longer than any delivery takes. An email claimed by an instance that stopped is sent after this time. */
    private static final Duration CLAIM = Duration.ofMinutes(5);

    private final EmailTemplateRepository templateRepository;
    private final EmailLogRepository logRepository;
    private final EmailGateway gateway;
    private final ApplicationDirectory applications;
    private final InterviewDirectory interviews;
    private final JobDirectory jobs;
    private final CalendarFiles calendarFiles;
    private final FailedEmailAlert failedEmailAlert;
    private final NotificationSettings settings;
    private final Clock clock;

    public EmailDispatcher(EmailTemplateRepository templateRepository, EmailLogRepository logRepository,
                           EmailGateway gateway, ApplicationDirectory applications, InterviewDirectory interviews,
                           JobDirectory jobs, CalendarFiles calendarFiles, FailedEmailAlert failedEmailAlert,
                           NotificationSettings settings, Clock clock) {
        this.templateRepository = templateRepository;
        this.logRepository = logRepository;
        this.gateway = gateway;
        this.applications = applications;
        this.interviews = interviews;
        this.jobs = jobs;
        this.calendarFiles = calendarFiles;
        this.failedEmailAlert = failedEmailAlert;
        this.settings = settings;
        this.clock = clock;
    }

    /** An email recorded and ready to deliver; {@code body} is the full body (may differ from the stored one). */
    public record Queued(EmailLog log, String body) {

        public boolean pending() {
            return log.getStatus() == EmailStatus.PENDING;
        }
    }

    private record Rendered(int version, String subject, String body, String storedBody, String skipReason) {
    }

    /** Renders and records the email (PENDING, or SKIPPED with the reason). */
    public Queued queue(EmailRequest request) {
        Rendered email = render(request);
        if (email.skipReason() != null) {
            log.info("Email {} not sent: {}", request.type(), email.skipReason());
        }
        EmailLog entry = email.skipReason() == null
                ? EmailLog.queue(request.type(), email.version(), request.recipient(), email.subject(),
                email.storedBody(), request.applicationId(), request.interviewId(), request.attachments(),
                request.eventId(), request.actor(), clock.instant())
                : EmailLog.skipped(request.type(), email.version(), request.recipient(), email.subject(),
                email.storedBody(), request.applicationId(), request.interviewId(), email.skipReason(),
                request.eventId(), request.actor(), clock.instant());
        return new Queued(logRepository.save(entry), email.body());
    }

    private Rendered render(EmailRequest request) {
        Optional<EmailTemplate> found = templateRepository.findByType(request.type());
        if (found.isEmpty()) {
            return new Rendered(0, "", "", "", "No template " + request.type());
        }
        EmailTemplate template = found.get();
        Map<String, String> variables = new HashMap<>(request.variables());
        variables.putIfAbsent("companyName", settings.getCompanyName());
        variables.putIfAbsent("careerSiteUrl", settings.getCareerSiteUrl());
        String body = TemplateRenderer.render(template.getBodyHtml(), variables, true);
        String stored = body;
        if (request.type().isSensitive()) {
            Map<String, String> redacted = new HashMap<>(variables);
            redacted.replaceAll((key, value) -> isConfidential(key) ? REMOVED : value);
            stored = TemplateRenderer.render(template.getBodyHtml(), redacted, true);
        }
        String skipReason = null;
        if (!template.isActive()) {
            skipReason = "Template " + request.type() + " is switched off";
        } else if (request.recipient() == null || request.recipient().isBlank()) {
            skipReason = "No recipient address";
        } else if (!settings.isEnabled()) {
            skipReason = "Email sending is disabled (ats.notification.enabled=false)";
        }
        return new Rendered(template.getVersion(), TemplateRenderer.render(template.getSubject(), variables, false),
                body, stored, skipReason);
    }

    /** Links open without a password; salaries and the notes about them are for the recipient only (NFR-SEC-10). */
    private static boolean isConfidential(String variable) {
        return variable.endsWith("Url") && !"careerSiteUrl".equals(variable) || variable.endsWith("Salary")
                || variable.endsWith("Notes") || "reason".equals(variable);
    }

    /** Queue and deliver now (in the caller's thread). Returns the log id. */
    public Long send(EmailRequest request) {
        Queued queued = queue(request);
        if (queued.pending()) {
            deliver(queued);
        }
        return queued.log().getId();
    }

    /** Does nothing when the email is being sent, was sent or was cancelled in the meantime. */
    public void deliver(Queued queued) {
        deliver(queued.log(), queued::body);
    }

    /**
     * Sends an email again. {@code current} prepares it anew from the event that asked for it: with a new link and the
     * details of now, or empty when it is not wanted any more, e.g. a reminder of a cancelled interview.
     */
    public void redeliver(EmailLog entry, Supplier<Optional<EmailRequest>> current) {
        deliver(entry, () -> current.get().map(request -> render(request).body()).orElse(null));
    }

    private void deliver(EmailLog entry, Supplier<String> content) {
        Instant now = clock.instant();
        if (!logRepository.claim(entry.getId(), now, now.plus(CLAIM))) {
            return;
        }
        try {
            String body = content.get();
            if (body == null) {
                entry.markSkipped("No longer needed");
            } else {
                gateway.send(new OutgoingEmail(settings.getFromAddress(), settings.getFromName(),
                        entry.getRecipient(), entry.getSubject(), body, TemplateRenderer.toPlainText(body),
                        attachments(entry)));
                entry.markSent(clock.instant());
            }
        } catch (RuntimeException ex) {
            log.warn("Email {} ({}) failed (attempt {}): {}", entry.getId(), entry.getType(),
                    entry.getAttempts() + 1, ex.getMessage());
            entry.markFailed(ex.getMessage(), clock.instant());
        }
        logRepository.save(entry);
        if (entry.getStatus() == EmailStatus.FAILED) {
            failedEmailAlert.raise();
        }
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
                case CALENDAR -> interviews.findById(ref.id()).ifPresent((InterviewInfo interview) ->
                        files.add(new OutgoingEmail.Attachment("interview.ics", CalendarFiles.contentType(interview),
                                calendarFiles.of(interview, jobTitle(interview.jobId()), entry.getRecipient()))));
            }
        }
        return files;
    }

    private String jobTitle(Long jobId) {
        return jobs.findById(jobId).map(JobInfo::title).orElse("");
    }
}

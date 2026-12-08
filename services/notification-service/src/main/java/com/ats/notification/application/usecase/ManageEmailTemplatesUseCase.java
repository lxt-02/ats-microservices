package com.ats.notification.application.usecase;

import com.ats.notification.application.response.EmailPreviewResponse;
import com.ats.notification.application.response.EmailTemplateResponse;
import com.ats.notification.application.service.NotificationSettings;
import com.ats.notification.domain.aggregate.EmailTemplate;
import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.repository.EmailTemplateRepository;
import com.ats.notification.domain.service.TemplateRenderer;
import com.ats.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** UC-04.4 Configure Email Templates. Changes apply to the next email, without restart (NFR-QA-05). */
@Service
public class ManageEmailTemplatesUseCase {

    private final EmailTemplateRepository repository;
    private final NotificationSettings settings;
    private final Clock clock;

    public ManageEmailTemplatesUseCase(EmailTemplateRepository repository, NotificationSettings settings, Clock clock) {
        this.repository = repository;
        this.settings = settings;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<EmailTemplateResponse> list() {
        return repository.findAll().stream().map(ManageEmailTemplatesUseCase::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public EmailTemplateResponse get(EmailType type) {
        return toResponse(load(type));
    }

    @Transactional
    public EmailTemplateResponse update(EmailType type, String name, String subject, String bodyHtml, boolean active,
                                        String actor) {
        EmailTemplate template = load(type);
        template.update(name, subject, bodyHtml, active, actor, clock.instant());
        return toResponse(repository.save(template));
    }

    /** Renders the saved template, or unsaved {@code subject}/{@code bodyHtml}, with sample values. */
    @Transactional(readOnly = true)
    public EmailPreviewResponse preview(EmailType type, String subject, String bodyHtml) {
        EmailTemplate template = load(type);
        Map<String, String> sample = new HashMap<>();
        for (String variable : type.allowedVariables()) {
            sample.put(variable, "[" + variable + "]");
        }
        sample.put("companyName", settings.getCompanyName());
        sample.put("candidateName", "Nguyen Van A");
        sample.put("jobTitle", "Senior Java Developer");
        sample.put("applicationCode", "APP-2026-00001");
        String body = TemplateRenderer.render(bodyHtml == null ? template.getBodyHtml() : bodyHtml, sample, true);
        return new EmailPreviewResponse(TemplateRenderer.render(subject == null ? template.getSubject() : subject,
                sample, false), body, TemplateRenderer.toPlainText(body));
    }

    private EmailTemplate load(EmailType type) {
        return repository.findByType(type)
                .orElseThrow(() -> new ResourceNotFoundException("Email template not found: " + type));
    }

    private static EmailTemplateResponse toResponse(EmailTemplate template) {
        return new EmailTemplateResponse(template.getType().name(), template.getName(), template.getSubject(),
                template.getBodyHtml(), template.getVersion(), template.isActive(),
                template.getType().allowedVariables(), template.getUpdatedAt(), template.getUpdatedBy());
    }
}

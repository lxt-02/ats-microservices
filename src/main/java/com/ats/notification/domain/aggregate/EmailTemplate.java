package com.ats.notification.domain.aggregate;

import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.exception.NotificationRuleViolation;
import com.ats.notification.domain.service.TemplateRenderer;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * UC-04.4 Configure Email Templates: one editable template per email type. Each save increases the version, which
 * every email log records (BRULE-07). A switched-off template stops that email.
 */
public class EmailTemplate {

    private static final int MAX_SUBJECT = 255;
    private static final int MAX_BODY = 50_000;

    private final Long id;
    private final EmailType type;
    private String name;
    private String subject;
    private String bodyHtml;
    private int version;
    private boolean active;
    private Instant updatedAt;
    private String updatedBy;

    private EmailTemplate(Long id, EmailType type, String name, String subject, String bodyHtml, int version,
                          boolean active, Instant updatedAt, String updatedBy) {
        this.id = id;
        this.type = Objects.requireNonNull(type);
        this.name = name;
        this.subject = subject;
        this.bodyHtml = bodyHtml;
        this.version = version;
        this.active = active;
        this.updatedAt = updatedAt;
        this.updatedBy = updatedBy;
    }

    public static EmailTemplate restore(Long id, EmailType type, String name, String subject, String bodyHtml,
                                        int version, boolean active, Instant updatedAt, String updatedBy) {
        return new EmailTemplate(id, type, name, subject, bodyHtml, version, active, updatedAt, updatedBy);
    }

    public void update(String newName, String newSubject, String newBody, boolean newActive, String actor,
                       Instant now) {
        String cleanSubject = require(newSubject, "Subject", MAX_SUBJECT);
        String cleanBody = require(newBody, "Body", MAX_BODY);
        Set<String> unknown = new LinkedHashSet<>(TemplateRenderer.placeholders(cleanSubject));
        unknown.addAll(TemplateRenderer.placeholders(cleanBody));
        unknown.removeAll(type.allowedVariables());
        if (!unknown.isEmpty()) {
            throw NotificationRuleViolation.unknownVariables(unknown, type.allowedVariables());
        }
        if (newName != null && !newName.isBlank()) {
            name = newName.trim().length() > 255 ? newName.trim().substring(0, 255) : newName.trim();
        }
        subject = cleanSubject.replaceAll("[\\r\\n]+", " ");
        bodyHtml = cleanBody;
        active = newActive;
        version++;
        updatedAt = now;
        updatedBy = actor;
    }

    private static String require(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        if (value.length() > max) {
            throw new IllegalArgumentException(field + " must be at most " + max + " characters");
        }
        return value.trim();
    }

    public Long getId() { return id; }
    public EmailType getType() { return type; }
    public String getName() { return name; }
    public String getSubject() { return subject; }
    public String getBodyHtml() { return bodyHtml; }
    public int getVersion() { return version; }
    public boolean isActive() { return active; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getUpdatedBy() { return updatedBy; }
}

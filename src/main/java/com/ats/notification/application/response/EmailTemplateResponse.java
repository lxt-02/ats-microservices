package com.ats.notification.application.response;

import java.time.Instant;
import java.util.Set;

public record EmailTemplateResponse(String type, String name, String subject, String bodyHtml, int version,
                                    boolean active, Set<String> variables, Instant updatedAt, String updatedBy) {
}

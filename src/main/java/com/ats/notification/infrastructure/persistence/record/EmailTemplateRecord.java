package com.ats.notification.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code email_templates}. */
@Getter
@Setter
@NoArgsConstructor
public class EmailTemplateRecord {

    private Long id;
    private String templateType;
    private String templateName;
    private String subject;
    private String bodyHtml;
    private Integer version;
    private Boolean active;
    private Instant updatedAt;
    private String updatedBy;
}

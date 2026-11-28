package com.ats.notification.domain.repository;

import com.ats.notification.domain.aggregate.EmailTemplate;
import com.ats.notification.domain.enums.EmailType;

import java.util.List;
import java.util.Optional;

public interface EmailTemplateRepository {

    Optional<EmailTemplate> findByType(EmailType type);

    List<EmailTemplate> findAll();

    EmailTemplate save(EmailTemplate template);
}

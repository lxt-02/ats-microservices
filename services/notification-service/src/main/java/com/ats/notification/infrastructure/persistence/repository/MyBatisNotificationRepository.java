package com.ats.notification.infrastructure.persistence.repository;

import com.ats.notification.application.port.out.EmailLogReadQuery;
import com.ats.notification.application.query.EmailLogSearchQuery;
import com.ats.notification.application.response.EmailLogResponse;
import com.ats.notification.domain.aggregate.ActionableEmailToken;
import com.ats.notification.domain.aggregate.EmailLog;
import com.ats.notification.domain.aggregate.EmailTemplate;
import com.ats.notification.domain.enums.EmailStatus;
import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.repository.ActionableEmailTokenRepository;
import com.ats.notification.domain.repository.EmailLogRepository;
import com.ats.notification.domain.repository.EmailTemplateRepository;
import com.ats.notification.domain.valueobject.AttachmentRef;
import com.ats.notification.infrastructure.persistence.mapper.NotificationMyBatisMapper;
import com.ats.notification.infrastructure.persistence.record.ActionableEmailTokenRecord;
import com.ats.notification.infrastructure.persistence.record.EmailLogRecord;
import com.ats.notification.infrastructure.persistence.record.EmailTemplateRecord;
import com.ats.shared.web.PageResponse;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Persistence of the notification tables (templates, email log, actionable tokens). */
@Repository
public class MyBatisNotificationRepository implements EmailTemplateRepository, EmailLogRepository,
        ActionableEmailTokenRepository, EmailLogReadQuery {

    private final NotificationMyBatisMapper mapper;

    public MyBatisNotificationRepository(NotificationMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    // ---- templates

    @Override
    public Optional<EmailTemplate> findByType(EmailType type) {
        return Optional.ofNullable(mapper.findTemplateByType(type.name())).map(MyBatisNotificationRepository::toTemplate);
    }

    @Override
    public List<EmailTemplate> findAll() {
        List<String> known = Arrays.stream(EmailType.values()).map(Enum::name).toList();
        return mapper.findAllTemplates().stream().filter(record -> known.contains(record.getTemplateType()))
                .map(MyBatisNotificationRepository::toTemplate).toList();
    }

    @Override
    public EmailTemplate save(EmailTemplate template) {
        EmailTemplateRecord record = new EmailTemplateRecord();
        record.setId(template.getId());
        record.setTemplateName(template.getName());
        record.setSubject(template.getSubject());
        record.setBodyHtml(template.getBodyHtml());
        record.setVersion(template.getVersion());
        record.setActive(template.isActive());
        record.setUpdatedAt(template.getUpdatedAt());
        record.setUpdatedBy(template.getUpdatedBy());
        mapper.updateTemplate(record);
        return findByType(template.getType()).orElseThrow();
    }

    private static EmailTemplate toTemplate(EmailTemplateRecord record) {
        return EmailTemplate.restore(record.getId(), EmailType.valueOf(record.getTemplateType()),
                record.getTemplateName(), record.getSubject(), record.getBodyHtml(),
                record.getVersion() == null ? 1 : record.getVersion(), Boolean.TRUE.equals(record.getActive()),
                record.getUpdatedAt(), record.getUpdatedBy());
    }

    // ---- email log

    @Override
    public EmailLog save(EmailLog log) {
        EmailLogRecord record = new EmailLogRecord();
        record.setId(log.getId());
        record.setEmailType(log.getType().name());
        record.setTemplateVersion(log.getTemplateVersion());
        record.setRecipient(log.getRecipient());
        record.setSubject(log.getSubject());
        record.setBodyHtml(log.getBodyHtml());
        record.setApplicationId(log.getApplicationId());
        record.setInterviewId(log.getInterviewId());
        record.setAttachments(AttachmentRef.format(log.getAttachments()));
        record.setEventId(log.getEventId());
        record.setStatus(log.getStatus().name());
        record.setAttempts(log.getAttempts());
        record.setLastError(log.getLastError());
        record.setNextAttemptAt(log.getNextAttemptAt());
        record.setSentAt(log.getSentAt());
        record.setCreatedAt(log.getCreatedAt());
        record.setCreatedBy(log.getCreatedBy());
        if (record.getId() == null) {
            mapper.insertLog(record);
        } else {
            mapper.updateLog(record);
        }
        return toLog(mapper.findLogById(record.getId()));
    }

    @Override
    public Optional<EmailLog> findById(Long id) {
        return Optional.ofNullable(mapper.findLogById(id)).map(MyBatisNotificationRepository::toLog);
    }

    @Override
    public List<EmailLog> findDue(Instant now, int limit) {
        return mapper.findDueLogs(now, limit).stream().map(MyBatisNotificationRepository::toLog).toList();
    }

    @Override
    public boolean claim(Long id, Instant now, Instant until) {
        return mapper.claimLog(id, now, until) == 1;
    }

    @Override
    public List<EmailLog> findSentWithContent(EmailType type, int limit) {
        return mapper.findSentWithContent(type.name(), limit).stream().map(MyBatisNotificationRepository::toLog)
                .toList();
    }

    @Override
    public void removeContent(Long id) {
        mapper.removeLogContent(id);
    }

    @Override
    public void erase(List<Long> applicationIds, String email) {
        mapper.eraseLogs(applicationIds, email);
    }

    @Override
    public boolean existsActive(EmailType type, Long applicationId) {
        return mapper.countActiveLogs(type.name(), applicationId) > 0;
    }

    @Override
    public PageResponse<EmailLogResponse> search(EmailLogSearchQuery query) {
        long total = mapper.countLogs(query);
        List<EmailLogResponse> items = mapper.searchLogs(query, query.size(), (query.page() - 1) * query.size())
                .stream().map(record -> new EmailLogResponse(record.getId(), record.getEmailType(),
                        record.getTemplateVersion() == null ? 0 : record.getTemplateVersion(), record.getRecipient(),
                        record.getSubject(), null, record.getApplicationId(), record.getInterviewId(),
                        record.getStatus(), record.getAttempts() == null ? 0 : record.getAttempts(),
                        record.getLastError(), record.getNextAttemptAt(), record.getSentAt(), record.getCreatedAt()))
                .toList();
        return PageResponse.of(items, query.page(), query.size(), total);
    }

    private static EmailLog toLog(EmailLogRecord record) {
        return EmailLog.restore(record.getId(), EmailType.valueOf(record.getEmailType()),
                record.getTemplateVersion() == null ? 0 : record.getTemplateVersion(), record.getRecipient(),
                record.getSubject(), record.getBodyHtml(), record.getApplicationId(), record.getInterviewId(),
                AttachmentRef.parse(record.getAttachments()), record.getEventId(), EmailStatus.valueOf(record.getStatus()),
                record.getAttempts() == null ? 0 : record.getAttempts(), record.getLastError(),
                record.getNextAttemptAt(), record.getSentAt(), record.getCreatedAt(), record.getCreatedBy());
    }

    // ---- actionable tokens

    @Override
    public ActionableEmailToken save(ActionableEmailToken token) {
        ActionableEmailTokenRecord record = new ActionableEmailTokenRecord();
        record.setId(token.getId());
        record.setTokenHash(token.getTokenHash());
        record.setApplicationId(token.getApplicationId());
        record.setHiringManagerId(token.getHiringManagerId());
        record.setExpiresAt(token.getExpiresAt());
        record.setUsedAt(token.getUsedAt());
        record.setDecision(token.getDecision());
        record.setCreatedAt(token.getCreatedAt());
        if (record.getId() == null) {
            mapper.insertToken(record);
        } else {
            mapper.updateToken(record);
        }
        return findByHash(token.getTokenHash()).orElseThrow();
    }

    @Override
    public Optional<ActionableEmailToken> findByHash(String tokenHash) {
        return Optional.ofNullable(mapper.findTokenByHash(tokenHash)).map(record -> ActionableEmailToken.restore(
                record.getId(), record.getTokenHash(), record.getApplicationId(), record.getHiringManagerId(),
                record.getExpiresAt(), record.getUsedAt(), record.getDecision(), record.getCreatedAt()));
    }
}

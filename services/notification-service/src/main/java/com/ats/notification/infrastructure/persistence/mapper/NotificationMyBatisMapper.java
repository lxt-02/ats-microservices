package com.ats.notification.infrastructure.persistence.mapper;

import com.ats.notification.application.query.EmailLogSearchQuery;
import com.ats.notification.infrastructure.persistence.record.ActionableEmailTokenRecord;
import com.ats.notification.infrastructure.persistence.record.EmailLogRecord;
import com.ats.notification.infrastructure.persistence.record.EmailTemplateRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

@Mapper
public interface NotificationMyBatisMapper {

    EmailTemplateRecord findTemplateByType(@Param("type") String type);

    List<EmailTemplateRecord> findAllTemplates();

    int updateTemplate(EmailTemplateRecord record);

    int insertLog(EmailLogRecord record);

    int updateLog(EmailLogRecord record);

    EmailLogRecord findLogById(@Param("id") Long id);

    List<EmailLogRecord> findDueLogs(@Param("now") Instant now, @Param("limit") int limit);

    int claimLog(@Param("id") Long id, @Param("now") Instant now, @Param("until") Instant until);

    List<EmailLogRecord> findSentWithContent(@Param("type") String type, @Param("limit") int limit);

    int removeLogContent(@Param("id") Long id);

    int eraseLogs(@Param("applicationIds") List<Long> applicationIds, @Param("email") String email);

    int countActiveLogs(@Param("type") String type, @Param("applicationId") Long applicationId);

    List<EmailLogRecord> searchLogs(@Param("q") EmailLogSearchQuery query, @Param("limit") int limit,
                                    @Param("offset") int offset);

    long countLogs(@Param("q") EmailLogSearchQuery query);

    int insertToken(ActionableEmailTokenRecord record);

    int updateToken(ActionableEmailTokenRecord record);

    ActionableEmailTokenRecord findTokenByHash(@Param("hash") String hash);
}

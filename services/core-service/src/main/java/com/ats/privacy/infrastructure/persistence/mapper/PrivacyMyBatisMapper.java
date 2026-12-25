package com.ats.privacy.infrastructure.persistence.mapper;

import com.ats.privacy.infrastructure.persistence.record.ConsentRecord;
import com.ats.privacy.infrastructure.persistence.record.PrivacyLinkRecord;
import com.ats.privacy.infrastructure.persistence.record.PrivacyNoticeRecord;
import com.ats.privacy.infrastructure.persistence.record.PrivacyRequestRecord;
import com.ats.privacy.infrastructure.persistence.record.PrivacySettingsRecord;
import com.ats.privacy.infrastructure.persistence.record.PrivacyStepRecord;
import com.ats.privacy.infrastructure.persistence.record.PrivacySubjectRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Mapper
public interface PrivacyMyBatisMapper {

    List<PrivacyNoticeRecord> findNotices(@Param("limit") int limit);

    int insertNotice(@Param("version") String version, @Param("content") String content, @Param("at") Instant at,
                     @Param("actor") String actor);

    int insertConsent(@Param("candidateId") Long candidateId, @Param("purpose") String purpose,
                      @Param("version") String version, @Param("givenBy") String givenBy, @Param("now") Instant now);

    int withdrawTalentPool(@Param("candidateIds") Collection<Long> candidateIds, @Param("now") Instant now);

    List<ConsentRecord> findTalentPool(@Param("candidateIds") Collection<Long> candidateIds);

    PrivacySettingsRecord findSettings();

    PrivacySettingsRecord lockSettings();

    int updateSettings(@Param("days") int days, @Param("months") int months, @Param("dueDays") int dueDays);

    int insertSettingsChange(@Param("oldValue") String oldValue, @Param("newValue") String newValue,
                             @Param("actor") String actor, @Param("now") Instant now);

    int insertLink(PrivacyLinkRecord record);

    boolean existsLinkSince(@Param("email") String email, @Param("since") Instant since);

    int updateLinkToken(@Param("id") Long id, @Param("hash") String hash, @Param("now") Instant now);

    PrivacyLinkRecord findLink(@Param("hash") String hash, @Param("now") Instant now);

    int deleteLink(@Param("id") Long id);

    int deleteExpiredLinks(@Param("now") Instant now);

    int insertRequest(PrivacyRequestRecord record);

    int updateRequest(PrivacyRequestRecord record);

    int insertSubjects(@Param("requestId") Long requestId, @Param("candidateIds") Collection<Long> candidateIds);

    int insertStep(@Param("requestId") Long requestId, @Param("service") String service);

    int confirmStep(@Param("requestId") Long requestId, @Param("service") String service, @Param("at") Instant at);

    PrivacyRequestRecord findRequest(@Param("id") Long id);

    PrivacyRequestRecord lockRequest(@Param("id") Long id);

    List<PrivacyRequestRecord> findRequests(@Param("all") boolean all, @Param("offset") int offset,
                                            @Param("limit") int limit);

    long countRequests(@Param("all") boolean all);

    List<Long> findIdsInProgress(@Param("createdBefore") Instant createdBefore, @Param("afterId") long afterId,
                                 @Param("limit") int limit);

    List<PrivacyStepRecord> findSteps(@Param("requestIds") Collection<Long> requestIds);

    List<PrivacySubjectRecord> findSubjects(@Param("requestIds") Collection<Long> requestIds);
}

package com.ats.offer.infrastructure.persistence.mapper;

import com.ats.offer.infrastructure.persistence.record.OfferApprovalRecord;
import com.ats.offer.infrastructure.persistence.record.OfferLinkRecord;
import com.ats.offer.infrastructure.persistence.record.OfferPolicyRecord;
import com.ats.offer.infrastructure.persistence.record.OfferRecord;
import com.ats.offer.infrastructure.persistence.record.SalaryLimitRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Mapper
public interface OfferMyBatisMapper {

    int insert(OfferRecord record);

    int update(OfferRecord record);

    OfferRecord findById(@Param("id") Long id);

    OfferRecord lockById(@Param("id") Long id);

    OfferRecord lockOpen(@Param("applicationId") Long applicationId);

    List<OfferRecord> findByApplicationId(@Param("applicationId") Long applicationId);

    List<OfferRecord> findWaitingFor(@Param("userId") Long userId);

    List<Long> findExpiredIds(@Param("now") Instant now, @Param("limit") int limit);

    List<Long> findIdsToRemind(@Param("askedBefore") Instant askedBefore, @Param("limit") int limit);

    int insertApproval(OfferApprovalRecord record);

    int updateApproval(OfferApprovalRecord record);

    List<OfferApprovalRecord> findApprovals(@Param("offerIds") Collection<Long> offerIds);

    int insertTransition(@Param("offerId") Long offerId, @Param("from") String from, @Param("to") String to,
                         @Param("note") String note, @Param("actor") String actor, @Param("at") Instant at);

    int insertLink(@Param("hash") String hash, @Param("offerId") Long offerId, @Param("approvalId") Long approvalId,
                   @Param("now") Instant now);

    OfferLinkRecord findLink(@Param("hash") String hash);

    int eraseNotes(@Param("applicationId") Long applicationId);

    int eraseApprovalComments(@Param("applicationId") Long applicationId);

    int eraseTransitionNotes(@Param("applicationId") Long applicationId);

    OfferPolicyRecord findPolicy();

    OfferPolicyRecord lockPolicy();

    List<SalaryLimitRecord> findLimits();

    int updatePolicy(@Param("email") String email, @Param("validityDays") int validityDays);

    int deleteLimits();

    int insertLimit(@Param("currency") String currency, @Param("maxSalary") BigDecimal maxSalary);

    int insertPolicyChange(@Param("oldValue") String oldValue, @Param("newValue") String newValue,
                           @Param("actor") String actor, @Param("now") Instant now);
}

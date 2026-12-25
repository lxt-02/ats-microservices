package com.ats.interview.infrastructure.persistence.mapper;

import com.ats.interview.domain.valueobject.BusyPeriod;
import com.ats.interview.infrastructure.persistence.record.InterviewRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

@Mapper
public interface InterviewMyBatisMapper {

    int insert(InterviewRecord record);

    int update(InterviewRecord record);

    InterviewRecord findActiveById(@Param("id") Long id);

    List<InterviewRecord> findActiveByApplicationId(@Param("applicationId") Long applicationId);

    InterviewRecord findScheduled(@Param("applicationId") Long applicationId, @Param("round") String round);

    int insertInterviewer(@Param("email") String email);

    String lockInterviewer(@Param("email") String email);

    InterviewRecord lockById(@Param("id") Long id);

    List<BusyPeriod> findBusy(@Param("email") String email, @Param("from") Instant from, @Param("to") Instant to);

    List<Long> findIdsToRemind(@Param("stage") int stage, @Param("now") Instant now, @Param("until") Instant until);

    int claimReminder(@Param("id") Long id, @Param("stage") int stage, @Param("now") Instant now,
                      @Param("until") Instant until);

    Instant findPlannedAt(@Param("id") Long id);

    int eraseTexts(@Param("candidateId") Long candidateId, @Param("now") Instant now);

    List<InterviewRecord> findWithFile(@Param("candidateId") Long candidateId);

    int forgetFile(@Param("id") Long id);
}

package com.ats.matching.infrastructure.persistence.mapper;

import com.ats.matching.infrastructure.persistence.record.JobInvitationRecord;
import com.ats.matching.infrastructure.persistence.record.MatchScoreRecord;
import com.ats.matching.infrastructure.persistence.record.MatchScoreRequestRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Mapper
public interface MatchingMyBatisMapper {

    int insertScore(@Param("applicationId") Long applicationId, @Param("jobId") Long jobId,
                    @Param("candidateId") Long candidateId, @Param("appliedAt") Instant appliedAt);

    int insertRequest(MatchScoreRequestRecord record);

    MatchScoreRequestRecord findRequest(@Param("id") Long id);

    List<MatchScoreRequestRecord> findRequests(@Param("createdBefore") Instant createdBefore,
                                               @Param("afterId") long afterId, @Param("limit") int limit);

    int deleteRequest(@Param("id") Long id);

    List<MatchScoreRecord> findTargets(@Param("applicationId") Long applicationId,
                                       @Param("candidateId") Long candidateId, @Param("jobId") Long jobId);

    List<Long> lock(@Param("applicationIds") Collection<Long> applicationIds);

    int updateScore(@Param("applicationId") Long applicationId, @Param("score") Integer score,
                    @Param("requiredMatched") int requiredMatched, @Param("breakdown") String breakdown,
                    @Param("formulaVersion") int formulaVersion, @Param("now") Instant now);

    List<MatchScoreRecord> findRanked(@Param("jobId") Long jobId, @Param("offset") int offset,
                                      @Param("limit") int limit);

    long countByJob(@Param("jobId") Long jobId);

    int deleteByCandidate(@Param("candidateId") Long candidateId);

    int insertInvitation(JobInvitationRecord record);

    JobInvitationRecord findInvitation(@Param("id") Long id);

    List<JobInvitationRecord> findInvitationsOf(@Param("candidateIds") Collection<Long> candidateIds);
}

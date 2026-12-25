package com.ats.candidate.infrastructure.persistence.mapper;

import com.ats.candidate.infrastructure.persistence.view.CandidateStateView;
import com.ats.candidate.infrastructure.persistence.view.FileKeyView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

@Mapper
public interface CandidateDataMapper {

    List<Long> findIdsByEmail(@Param("email") String email);

    Long lock(@Param("id") Long id);

    CandidateStateView findState(@Param("id") Long id);

    List<CandidateStateView> findClosed(@Param("closedBefore") Instant closedBefore, @Param("afterId") long afterId,
                                        @Param("limit") int limit);

    List<Long> findApplicationIds(@Param("candidateId") Long candidateId);

    int eraseCandidate(@Param("id") Long id, @Param("now") Instant now);

    int eraseSkills(@Param("candidateId") Long candidateId);

    int eraseCvs(@Param("candidateId") Long candidateId, @Param("now") Instant now);

    int eraseApplications(@Param("candidateId") Long candidateId);

    int eraseTransitionNotes(@Param("candidateId") Long candidateId);

    int eraseNotes(@Param("candidateId") Long candidateId);

    List<FileKeyView> findFilesToDelete(@Param("candidateId") Long candidateId);

    int forgetFile(@Param("cvId") Long cvId);
}

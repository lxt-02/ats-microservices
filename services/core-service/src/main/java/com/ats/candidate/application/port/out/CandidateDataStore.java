package com.ats.candidate.application.port.out;

import com.ats.candidate.application.contract.CandidateLifecycle;

import java.time.Instant;
import java.util.Map;

/** The candidate tables as the privacy module needs them. */
public interface CandidateDataStore extends CandidateLifecycle {

    /** Name, contact details, skills, CVs, cover letters and notes. The keys of the CV files stay until they are deleted. */
    void anonymise(Long candidateId, Instant now);

    /** CV id and file key of an erased candidate. */
    Map<Long, String> findFilesToDelete(Long candidateId);

    void forgetFile(Long cvId);
}
